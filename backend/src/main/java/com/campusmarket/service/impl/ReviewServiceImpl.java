package com.campusmarket.service.impl;

import com.campusmarket.ai.ItemPublishedEvent;
import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.BatchReviewResponse;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.AuditLog;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.ItemStatusMachine;
import com.campusmarket.service.ItemStatusMachine.Action;
import com.campusmarket.service.OrderStatusMachine;
import com.campusmarket.service.ReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理端审核实现：状态流转全部交给 {@link ItemStatusMachine}，每次动作写 audit_log。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private static final int EXPIRE_DAYS = 30;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_BATCH_SIZE = 50;

    private final ItemRepository itemRepository;
    private final AuditLogRepository auditLogRepository;
    private final ClaimRepository claimRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> pending(int page, int pageSize, String type, String keyword) {
        String normalizedType = (type == null || type.isBlank()) ? null : type.trim();
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        PageRequest pageable = PageRequest.of(
                page < 1 ? 0 : page - 1,
                pageSize < 1 ? 20 : Math.min(pageSize, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"))
        );
        return PageResponse.of(itemRepository.searchPending(normalizedType, normalizedKeyword, pageable),
                ItemResponse::from);
    }

    @Override
    @Transactional
    public ItemResponse approve(Long itemId, Long operatorId) {
        Item item = requireItem(itemId);
        String from = item.getStatus();
        String to = ItemStatusMachine.next(from, Action.APPROVE);

        LocalDateTime now = LocalDateTime.now();
        item.setStatus(to);
        item.setPublishedAt(now);
        item.setExpireAt(now.plusDays(EXPIRE_DAYS));
        Item saved = itemRepository.saveAndFlush(item);

        writeAudit(operatorId, "ITEM_APPROVE", itemId, null, from, to);
        log.info("[Review] 审核通过：itemId={}，operatorId={}，{} -> {}", itemId, operatorId, from, to);
        // 事务提交后再异步做 AI 撮合：既不影响审核响应时间，也不会在事务里发网络请求
        eventPublisher.publishEvent(new ItemPublishedEvent(itemId));
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional
    public ItemResponse reject(Long itemId, Long operatorId, String reason) {
        String trimmed = requireReason(reason, "驳回原因不能为空");

        Item item = requireItem(itemId);
        String from = item.getStatus();
        String to = ItemStatusMachine.next(from, Action.REJECT);

        item.setStatus(to);
        item.setRejectReason(trimmed);
        Item saved = itemRepository.saveAndFlush(item);

        writeAudit(operatorId, "ITEM_REJECT", itemId, trimmed, from, to);
        log.info("[Review] 审核驳回：itemId={}，operatorId={}，{} -> {}，原因={}",
                itemId, operatorId, from, to, trimmed);
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional
    public ItemResponse takedown(Long itemId, Long operatorId, String reason) {
        String trimmed = requireReason(reason, "下架原因不能为空");

        Item item = requireItem(itemId);
        String from = item.getStatus();
        String to = ItemStatusMachine.next(from, Action.OFFLINE);

        item.setStatus(to);
        item.setCloseReason(trimmed);
        Item saved = itemRepository.saveAndFlush(item);

        // 信息下架后，进行中的认领单必须一起失效，否则会出现"认领一个不存在的信息"。
        // 状态迁移仍交给 OrderStatusMachine（INVALIDATE: 待处理 → 已失效），不在业务代码里写裸字符串。
        // invalid_reason 受 ck_claim_invalid_reason 约束，只能写枚举值（ITEM_TAKEN_DOWN）
        List<Claim> pendingClaims = claimRepository.findByItemIdAndStatus(itemId, OrderStatusMachine.PENDING);
        for (Claim claim : pendingClaims) {
            claim.setStatus(OrderStatusMachine.next(claim.getStatus(), OrderStatusMachine.Action.INVALIDATE));
            claim.setInvalidReason("ITEM_TAKEN_DOWN");
        }
        claimRepository.saveAllAndFlush(pendingClaims);

        writeAudit(operatorId, "ITEM_TAKEDOWN", itemId, trimmed, from, to);
        log.info("[Review] 信息下架：itemId={}，operatorId={}，{} -> {}，原因={}，联动失效认领单 {} 条",
                itemId, operatorId, from, to, trimmed, pendingClaims.size());
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional
    public BatchReviewResponse batch(List<Long> itemIds, String action, String reason, Long operatorId) {
        if (itemIds == null || itemIds.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "请选择至少一条待审信息");
        }
        if (itemIds.size() > MAX_BATCH_SIZE) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "单次最多审核 " + MAX_BATCH_SIZE + " 条");
        }
        String normalizedAction = action == null ? "" : action.trim().toUpperCase();
        String trimmedReason = reason == null ? null : reason.trim();
        if ("REJECT".equals(normalizedAction) && (trimmedReason == null || trimmedReason.isBlank())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "驳回原因不能为空");
        }
        if (!"APPROVE".equals(normalizedAction) && !"REJECT".equals(normalizedAction)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "审核动作只能是 APPROVE 或 REJECT");
        }

        int processed = 0;
        List<Long> skipped = new ArrayList<>();
        // 逐条处理：状态不允许（已被审核过）的条目跳过并记下来，不整批失败
        for (Long itemId : itemIds) {
            try {
                if ("APPROVE".equals(normalizedAction)) {
                    approve(itemId, operatorId);
                } else {
                    reject(itemId, operatorId, trimmedReason);
                }
                processed++;
            } catch (BizException ex) {
                // 只有"状态不允许/不存在"这类可预期的业务异常才跳过；其它异常继续抛出
                if (ex.getErrorCode() != ErrorCode.STATE_CONFLICT && ex.getErrorCode() != ErrorCode.NOT_FOUND) {
                    throw ex;
                }
                skipped.add(itemId);
                log.warn("[Review] 批量审核跳过：itemId={}，原因={}", itemId, ex.getMessage());
            }
        }
        log.info("[Review] 批量审核完成：action={}，operatorId={}，成功 {} 条，跳过 {} 条",
                normalizedAction, operatorId, processed, skipped.size());
        return new BatchReviewResponse(processed, skipped.size(), skipped);
    }

    private Item requireItem(Long itemId) {
        return itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));
    }

    private String requireReason(String reason, String message) {
        if (reason == null || reason.isBlank()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, message);
        }
        return reason.trim();
    }

    private void writeAudit(Long operatorId, String action, Long itemId, String reason, String from, String to) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operatorId);
        log.setAction(action);
        log.setTargetType("ITEM");
        log.setTargetId(itemId);
        log.setReason(reason);
        log.setDetailJson("{\"from\":\"" + from + "\",\"to\":\"" + to + "\"}");
        auditLogRepository.save(log);
    }
}
