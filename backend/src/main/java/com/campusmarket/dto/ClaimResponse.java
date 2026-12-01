package com.campusmarket.dto;

import com.campusmarket.entity.Claim;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 认领单对外视图。
 *
 * <p>{@code featureDesc} 是核验用的独有特征，只对认领人与发布者可见，
 * 因此不放进任何公开列表接口。</p>
 */
public record ClaimResponse(
        Long id,
        Long itemId,
        Long claimantId,
        String status,
        String featureDesc,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt
) {

    public static ClaimResponse from(Claim claim) {
        return new ClaimResponse(
                claim.getId(),
                claim.getItemId(),
                claim.getClaimantId(),
                claim.getStatus(),
                claim.getFeatureDesc(),
                claim.getCreatedAt()
        );
    }
}
