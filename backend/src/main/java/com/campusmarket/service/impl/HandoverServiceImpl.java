package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.HandoverRequest;
import com.campusmarket.dto.HandoverResponse;
import com.campusmarket.dto.HandoverRevisionResponse;
import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Handover;
import com.campusmarket.entity.HandoverRevision;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.HandoverRepository;
import com.campusmarket.repository.HandoverRevisionRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.HandoverService;
import com.campusmarket.service.OrderStatusMachine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 交接表单实现。
 *
 * <p>数据权限：只有认领单的申请人（claimant）与发布者（publisher）能读写，
 * 管理员也不参与交接（不授予 handover:*）。写入前必须确认认领单处于「已接受」，
 * 避免物品还没确认就把时间地点填进去。</p>
 *
 * <p>历史版本：每次保存都追加一行 handover_revision，旧版本不覆盖；
 * 版本号按该认领单已有最大值 +1，库里有 (handover_id, revision_no) 唯一索引兜底。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HandoverServiceImpl implements HandoverService {

    private final ClaimRepository claimRepository;
    private final ItemRepository itemRepository;
    private final HandoverRepository handoverRepository;
    private final HandoverRevisionRepository revisionRepository;
    private final AppUserRepository appUserRepository;

    @Override
    @Transactional(readOnly = true)
    public HandoverResponse get(Long claimId, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        requireParty(claim, item, currentUserId, "查看交接表单");

        return handoverRepository.findByClaimId(claimId)
                .map(handover -> HandoverResponse.from(handover, nicknameOf(handover.getUpdatedBy())))
                .orElseGet(() -> HandoverResponse.empty(claimId));
    }

    @Override
    @Transactional
    public HandoverResponse save(Long claimId, HandoverRequest request, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        requireParty(claim, item, currentUserId, "填写交接表单");

        if (!OrderStatusMachine.ACCEPTED.equals(claim.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "当前状态「" + OrderStatusMachine.label(claim.getStatus()) + "」不允许填写交接表单");
        }

        String place = request.place().trim();
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();

        Handover handover = handoverRepository.findByClaimId(claimId).orElseGet(() -> {
            Handover created = new Handover();
            created.setClaimId(claimId);
            created.setVersion(0);
            return created;
        });
        handover.setHandoverTime(request.handoverTime());
        handover.setPlace(place);
        handover.setNote(note);
        handover.setUpdatedBy(currentUserId);
        handover.setVersion(handover.getVersion() == null ? 0 : handover.getVersion() + 1);
        Handover saved = handoverRepository.saveAndFlush(handover);

        int nextRevision = revisionRepository.findFirstByClaimIdOrderByRevisionNoDesc(claimId)
                .map(latest -> latest.getRevisionNo() + 1)
                .orElse(1);
        HandoverRevision revision = new HandoverRevision();
        revision.setHandoverId(saved.getId());
        revision.setClaimId(claimId);
        revision.setRevisionNo(nextRevision);
        revision.setHandoverTime(saved.getHandoverTime());
        revision.setPlace(saved.getPlace());
        revision.setNote(saved.getNote());
        revision.setEditedBy(currentUserId);
        revisionRepository.save(revision);

        log.info("[Handover] 保存交接约定：claimId={}, operatorId={}, version={}, revisionNo={}",
                claimId, currentUserId, saved.getVersion(), nextRevision);
        return HandoverResponse.from(saved, nicknameOf(currentUserId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HandoverRevisionResponse> history(Long claimId, Long currentUserId) {
        Claim claim = loadClaim(claimId);
        Item item = loadItem(claim.getItemId());
        requireParty(claim, item, currentUserId, "查看交接历史");

        List<HandoverRevision> revisions = revisionRepository.findByClaimIdOrderByRevisionNoDesc(claimId);
        Map<Long, String> nicknames = nicknamesOf(revisions.stream()
                .map(HandoverRevision::getEditedBy)
                .collect(Collectors.toSet()));
        return revisions.stream()
                .map(revision -> HandoverRevisionResponse.from(revision, nicknames.get(revision.getEditedBy())))
                .toList();
    }

    private Claim loadClaim(Long claimId) {
        return claimRepository.findById(claimId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "认领单不存在"));
    }

    private Item loadItem(Long itemId) {
        return itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));
    }

    /** 认领单双方：申请人或发布者。其他人（含管理员）一律 10007。 */
    private void requireParty(Claim claim, Item item, Long currentUserId, String action) {
        boolean party = claim.getClaimantId().equals(currentUserId) || item.getPublisherId().equals(currentUserId);
        if (!party) {
            log.warn("[Handover] 越权{}被拒绝：claimId={}, currentUserId={}", action, claim.getId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER, "只有认领单双方可以操作交接表单");
        }
    }

    private String nicknameOf(Long userId) {
        if (userId == null) {
            return null;
        }
        return appUserRepository.findById(userId).map(AppUser::getNickname).orElse(null);
    }

    private Map<Long, String> nicknamesOf(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> nicknames = new java.util.HashMap<>();
        for (AppUser user : appUserRepository.findAllById(userIds)) {
            nicknames.put(user.getId(), user.getNickname());
        }
        return nicknames;
    }
}
