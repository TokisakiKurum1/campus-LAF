package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ClaimResponse;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.ClaimService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认领单业务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimServiceImpl implements ClaimService {

    private final ClaimRepository claimRepository;
    private final ItemRepository itemRepository;

    @Override
    @Transactional(readOnly = true)
    public ClaimResponse getById(Long claimId, Long currentUserId) {
        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "认领单不存在"));

        Item item = itemRepository.findById(claim.getItemId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        boolean claimant = claim.getClaimantId().equals(currentUserId);
        boolean publisher = item.getPublisherId().equals(currentUserId);
        if (!claimant && !publisher) {
            log.warn("越权查看认领单被拒绝：claimId={}, claimantId={}, publisherId={}, currentUserId={}",
                    claimId, claim.getClaimantId(), item.getPublisherId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER);
        }

        return ClaimResponse.from(claim);
    }
}
