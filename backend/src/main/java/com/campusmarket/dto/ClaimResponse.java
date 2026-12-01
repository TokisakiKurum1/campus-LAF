package com.campusmarket.dto;

import com.campusmarket.entity.Claim;
import com.campusmarket.service.OrderStatusMachine;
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
        String statusLabel,
        String featureDesc,
        String rejectReason,
        String cancelReason,
        String invalidReason,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime expireAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime acceptedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime publisherConfirmedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime claimantConfirmedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime completedAt,
        boolean autoCompleted,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime updatedAt
) {

    public static ClaimResponse from(Claim claim) {
        return new ClaimResponse(
                claim.getId(),
                claim.getItemId(),
                claim.getClaimantId(),
                claim.getStatus(),
                OrderStatusMachine.label(claim.getStatus()),
                claim.getFeatureDesc(),
                claim.getRejectReason(),
                claim.getCancelReason(),
                claim.getInvalidReason(),
                claim.getExpireAt(),
                claim.getAcceptedAt(),
                claim.getPublisherConfirmedAt(),
                claim.getClaimantConfirmedAt(),
                claim.getCompletedAt(),
                claim.isAutoCompleted(),
                claim.getCreatedAt(),
                claim.getUpdatedAt()
        );
    }
}
