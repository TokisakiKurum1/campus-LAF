package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ClaimCreateRequest;
import com.campusmarket.dto.ClaimResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.ClaimService;
import com.campusmarket.service.ItemStatusMachine;
import com.campusmarket.service.MessageService;
import com.campusmarket.service.OrderStatusMachine;
import com.campusmarket.service.OrderStatusMachine.Action;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 认领单服务实现。
 *
 * <p>关键并发点：发布者确认时先用 {@code SELECT ... FOR UPDATE} 锁住失物信息行，
 * 再在同一个事务里迁移认领单、迁移信息状态、取消其余申请。
 * 数据库层还有 {@code uk_claim_active_item} 生成列唯一索引兜底，
 * 即使两侧同时确认，也只会有一条写入成功。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimServiceImpl implements ClaimService {

    /** 待处理申请的有效期。 */
    private static final long PENDING_TIMEOUT_HOURS = 48;

    /** 一方确认后等待另一方响应的时长。 */
    private static final long CONFIRM_TIMEOUT_HOURS = 48;

    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "SUPER_ADMIN");

    private static final String OTHER_ACCEPTED_REASON = "该信息已被其他申请人确认";

    private final ClaimRepository claimRepository;
    private final ItemRepository itemRepository;
    private final MessageService messageService;

    @Override
    @Transactional
    public ClaimResponse create(Long itemId, ClaimCreateRequest request, Long currentUserId) {
        // 锁住信息行：与「发布者确认」串行化。否则可能读到 PUBLISHED 的旧快照，
        // 在别人确认成功后仍插入一条待处理申请，形成"信息已认领中、却还有待处理申请"的脏状态。
        Item item = itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        if (item.getPublisherId().equals(currentUserId)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "不能认领自己发布的信息");
        }
        if (!ItemStatusMachine.PUBLISHED.equals(item.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "当前状态「" + ItemStatusMachine.label(item.getStatus()) + "」的信息不可认领");
        }
        boolean pendingExists = claimRepository.findByItemIdAndStatus(itemId, OrderStatusMachine.PENDING).stream()
                .anyMatch(claim -> claim.getClaimantId().equals(currentUserId));
        if (pendingExists) {
            throw new BizException(ErrorCode.DUPLICATE, "你已发起过该信息的认领申请，请等待发布者处理");
        }

        Claim claim = new Claim();
        claim.setItemId(itemId);
        claim.setClaimantId(currentUserId);
        claim.setFeatureDesc(request.featureDesc().trim());
        claim.setStatus(OrderStatusMachine.next(OrderStatusMachine.NEW, Action.CREATE));
        claim.setExpireAt(LocalDateTime.now().plusHours(PENDING_TIMEOUT_HOURS));
        try {
            claimRepository.saveAndFlush(claim);
        } catch (DataIntegrityViolationException ex) {
            // uk_claim_active_claimant 兜底：并发下两条同人同信息的待处理申请，后写的那条撞唯一键
            throw new BizException(ErrorCode.DUPLICATE, "你已发起过该信息的认领申请，请等待发布者处理");
        }
        log.info("[Claim] 发起认领：claimId={}, itemId={}, claimantId={}", claim.getId(), itemId, currentUserId);
        return ClaimResponse.from(claim);
    }

    /**
     * 发布者确认。整段必须在一个事务里：锁信息行 → 迁移认领单 → 迁移信息 → 取消其余申请。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClaimResponse accept(Long claimId, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        // 先锁信息行，保证同一信息的并发确认被串行化
        Item item = itemRepository.findByIdForUpdate(claim.getItemId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        if (!item.getPublisherId().equals(currentUserId)) {
            log.warn("[Claim] 越权确认认领被拒绝：claimId={}, publisherId={}, currentUserId={}",
                    claimId, item.getPublisherId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER);
        }
        // 定时任务还没跑到的过期申请，也应按"已失效"处理，避免接受一条早就过期的申请
        if (claim.getExpireAt() != null && claim.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该认领申请已超时失效，请让申请人重新发起");
        }
        String acceptedStatus = OrderStatusMachine.next(claim.getStatus(), Action.ACCEPT);
        if (!ItemStatusMachine.PUBLISHED.equals(item.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "当前状态「" + ItemStatusMachine.label(item.getStatus()) + "」的信息不可确认认领");
        }
        boolean otherAccepted = claimRepository
                .findByItemIdAndStatus(item.getId(), OrderStatusMachine.ACCEPTED).stream()
                .anyMatch(existing -> !existing.getId().equals(claimId));
        if (otherAccepted) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该信息已有确认中的认领单");
        }

        claim.setStatus(acceptedStatus);
        claim.setAcceptedAt(LocalDateTime.now());
        item.setStatus(ItemStatusMachine.next(item.getStatus(), ItemStatusMachine.Action.RESERVE));

        List<Claim> others = claimRepository
                .findByItemIdAndStatus(item.getId(), OrderStatusMachine.PENDING).stream()
                .filter(other -> !other.getId().equals(claimId))
                .toList();
        for (Claim other : others) {
            other.setStatus(OrderStatusMachine.next(other.getStatus(), Action.AUTO_CANCEL));
            other.setCancelReason(OTHER_ACCEPTED_REASON);
        }
        claimRepository.saveAll(others);
        claimRepository.saveAndFlush(claim);
        // 站内通知：被接受的一方 + 被系统取消的其他申请人（对方不必自己刷页面才知道结果）
        messageService.notify(claim.getClaimantId(), "CLAIM_ACCEPTED", "认领申请已通过",
                "你申请认领的《" + item.getTitle() + "》已被发布者确认，请按约定完成交接。", "CLAIM", claim.getId());
        for (Claim other : others) {
            messageService.notify(other.getClaimantId(), "CLAIM_CANCELLED", "认领申请已取消",
                    "《" + item.getTitle() + "》已被其他申请人确认，你的申请自动取消。", "CLAIM", other.getId());
        }
        itemRepository.saveAndFlush(item);

        log.info("[Claim] 确认认领：claimId={}, itemId={}, 同步取消 {} 条待处理申请", claimId, item.getId(), others.size());
        return ClaimResponse.from(claim);
    }

    @Override
    @Transactional
    public ClaimResponse reject(Long claimId, String reason, Long currentUserId) {
        if (reason == null || reason.isBlank()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "拒绝原因不能为空");
        }
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        requirePublisher(item, currentUserId, "拒绝认领");

        claim.setStatus(OrderStatusMachine.next(claim.getStatus(), Action.REJECT));
        claim.setRejectReason(reason.trim());
        claimRepository.saveAndFlush(claim);
        messageService.notify(claim.getClaimantId(), "CLAIM_REJECTED", "认领申请被拒绝",
                "《" + item.getTitle() + "》的发布者拒绝了你的申请，原因：" + claim.getRejectReason(), "CLAIM", claim.getId());
        log.info("[Claim] 拒绝认领：claimId={}, itemId={}, operatorId={}, 原因={}",
                claimId, item.getId(), currentUserId, claim.getRejectReason());
        return ClaimResponse.from(claim);
    }

    @Override
    @Transactional
    public ClaimResponse withdraw(Long claimId, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        if (!claim.getClaimantId().equals(currentUserId)) {
            throw new BizException(ErrorCode.NOT_OWNER);
        }
        claim.setStatus(OrderStatusMachine.next(claim.getStatus(), Action.WITHDRAW));
        claim.setCancelReason("申请人主动撤回");
        claimRepository.saveAndFlush(claim);
        log.info("[Claim] 撤回申请：claimId={}, claimantId={}", claimId, currentUserId);
        return ClaimResponse.from(claim);
    }

    @Override
    @Transactional
    public ClaimResponse cancel(Long claimId, String reason, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        boolean party = claim.getClaimantId().equals(currentUserId) || item.getPublisherId().equals(currentUserId);
        if (!party) {
            throw new BizException(ErrorCode.NOT_OWNER);
        }
        claim.setStatus(OrderStatusMachine.next(claim.getStatus(), Action.CANCEL));
        claim.setCancelReason(reason == null || reason.isBlank() ? "双方协商取消交接" : reason.trim());

        if (ItemStatusMachine.CLAIMING.equals(item.getStatus())) {
            item.setStatus(ItemStatusMachine.next(item.getStatus(), ItemStatusMachine.Action.RELEASE));
            itemRepository.saveAndFlush(item);
        }
        claimRepository.saveAndFlush(claim);
        log.info("[Claim] 取消交接：claimId={}, itemId={}, operatorId={}, 原因={}",
                claimId, item.getId(), currentUserId, claim.getCancelReason());
        return ClaimResponse.from(claim);
    }

    @Override
    @Transactional
    public ClaimResponse confirm(Long claimId, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        boolean isPublisher = item.getPublisherId().equals(currentUserId);
        boolean isClaimant = claim.getClaimantId().equals(currentUserId);
        if (!isPublisher && !isClaimant) {
            throw new BizException(ErrorCode.NOT_OWNER);
        }
        if (!OrderStatusMachine.ACCEPTED.equals(claim.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "当前状态「" + OrderStatusMachine.label(claim.getStatus()) + "」不允许执行「完成交接」");
        }

        LocalDateTime now = LocalDateTime.now();
        if (isPublisher) {
            claim.setPublisherConfirmedAt(now);
        } else {
            claim.setClaimantConfirmedAt(now);
        }

        if (claim.getPublisherConfirmedAt() != null && claim.getClaimantConfirmedAt() != null) {
            claim.setStatus(OrderStatusMachine.next(claim.getStatus(), Action.COMPLETE));
            claim.setCompletedAt(now);
            if (ItemStatusMachine.CLAIMING.equals(item.getStatus())) {
                item.setStatus(ItemStatusMachine.next(item.getStatus(), ItemStatusMachine.Action.SOLD));
                itemRepository.saveAndFlush(item);
            }
            log.info("[Claim] 交接完成：claimId={}, itemId={}", claimId, item.getId());
            // 双方都该收到"交接已完成"的通知（谁点最后一下不一定，所以两个人都发）
            messageService.notify(claim.getClaimantId(), "CLAIM_COMPLETED", "交接已完成",
                    "《" + item.getTitle() + "》的交接已确认完成，可以互相评价。", "CLAIM", claim.getId());
            messageService.notify(item.getPublisherId(), "CLAIM_COMPLETED", "交接已完成",
                    "《" + item.getTitle() + "》的交接已确认完成，可以互相评价。", "CLAIM", claim.getId());
        }
        claimRepository.saveAndFlush(claim);
        return ClaimResponse.from(claim);
    }

    @Override
    @Transactional(readOnly = true)
    public ClaimResponse detail(Long claimId, Long currentUserId, String role) {
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        boolean admin = ADMIN_ROLES.contains(role);
        boolean party = claim.getClaimantId().equals(currentUserId) || item.getPublisherId().equals(currentUserId);
        if (!admin && !party) {
            log.warn("[Claim] 越权查看认领单被拒绝：claimId={}, currentUserId={}", claimId, currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER, "无权查看该认领单");
        }
        return ClaimResponse.from(claim);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> received(Long itemId, int page, int pageSize, Long currentUserId) {
        Item item = loadItem(itemId);
        requirePublisher(item, currentUserId, "查看收到的认领申请");
        Page<Claim> result = claimRepository.findByItemIdAndStatusIn(itemId, List.of(
                        OrderStatusMachine.PENDING,
                        OrderStatusMachine.ACCEPTED,
                        OrderStatusMachine.COMPLETED,
                        OrderStatusMachine.REJECTED,
                        OrderStatusMachine.CANCELLED,
                        OrderStatusMachine.EXPIRED),
                pageRequest(page, pageSize, "createdAt"));
        return PageResponse.of(result, ClaimResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> mine(String role, int page, int pageSize, Long currentUserId) {
        boolean sellerView = "seller".equalsIgnoreCase(role);
        if (!sellerView && !"buyer".equalsIgnoreCase(role)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "role 只能是 buyer 或 seller");
        }
        Pageable pageable = pageRequest(page, pageSize, "createdAt");
        Page<Claim> result = sellerView
                ? claimRepository.findReceivedByPublisher(currentUserId, pageable)
                : claimRepository.findByClaimantId(currentUserId, pageable);
        return PageResponse.of(result, ClaimResponse::from);
    }

    @Override
    @Transactional
    public int expireOverdue() {
        List<Claim> overdue = claimRepository
                .findByStatusAndExpireAtBefore(OrderStatusMachine.PENDING, LocalDateTime.now());
        for (Claim claim : overdue) {
            claim.setStatus(OrderStatusMachine.next(claim.getStatus(), Action.EXPIRE));
            claim.setInvalidReason("TIMEOUT");
        }
        claimRepository.saveAll(overdue);
        if (!overdue.isEmpty()) {
            log.info("[Claim] 超时未处理自动失效：{} 条", overdue.size());
        }
        return overdue.size();
    }

    @Override
    @Transactional
    public int autoCompleteOverdue() {
        LocalDateTime threshold = LocalDateTime.now().minusHours(CONFIRM_TIMEOUT_HOURS);
        List<Claim> candidates = new java.util.ArrayList<>();
        candidates.addAll(claimRepository.findByStatusAndPublisherConfirmedAtBefore(OrderStatusMachine.ACCEPTED, threshold));
        candidates.addAll(claimRepository.findByStatusAndClaimantConfirmedAtBefore(OrderStatusMachine.ACCEPTED, threshold));

        int completed = 0;
        for (Claim claim : candidates.stream().distinct().toList()) {
            if (!OrderStatusMachine.ACCEPTED.equals(claim.getStatus())) {
                continue;
            }
            claim.setStatus(OrderStatusMachine.next(claim.getStatus(), Action.AUTO_COMPLETE));
            claim.setAutoCompleted(true);
            claim.setCompletedAt(LocalDateTime.now());
            // 未表态一方的时间戳保持 null：autoCompleted=true 已能区分"自动完成"，
            // 回填一个假的确认时间会让事后追责看不出到底谁没确认。
            Item item = itemRepository.findById(claim.getItemId()).orElse(null);
            if (item != null && ItemStatusMachine.CLAIMING.equals(item.getStatus())) {
                item.setStatus(ItemStatusMachine.next(item.getStatus(), ItemStatusMachine.Action.SOLD));
                itemRepository.saveAndFlush(item);
            }
            completed++;
        }
        claimRepository.saveAll(candidates.stream().distinct().toList());
        return completed;
    }

    private Claim loadClaim(Long claimId) {
        return claimRepository.findById(claimId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "认领单不存在"));
    }

    private Item loadItem(Long itemId) {
        return itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));
    }

    private void requirePublisher(Item item, Long currentUserId, String action) {
        if (!item.getPublisherId().equals(currentUserId)) {
            log.warn("越权{}被拒绝：itemId={}, publisherId={}, currentUserId={}",
                    action, item.getId(), item.getPublisherId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER);
        }
    }

    private Pageable pageRequest(int page, int pageSize, String sortProperty) {
        int normalizedPage = Math.max(page, 1) - 1;
        int normalizedSize = pageSize <= 0 ? 20 : Math.min(pageSize, 50);
        return PageRequest.of(normalizedPage, normalizedSize, Sort.by(Sort.Direction.DESC, sortProperty));
    }
}
