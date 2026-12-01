package com.campusmarket.dto;

import com.campusmarket.entity.ClaimReview;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 评价的对外视图：只暴露评分、内容、评价人与时间，不含任何联系方式。
 */
public record ReviewResponse(
        Long id,
        Long claimId,
        Long itemId,
        Integer rating,
        String content,
        String reviewerNickname,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai") LocalDateTime createdAt
) {

    public static ReviewResponse from(ClaimReview review, String reviewerNickname) {
        return new ReviewResponse(
                review.getId(),
                review.getClaimId(),
                review.getItemId(),
                review.getRating(),
                review.getContent(),
                reviewerNickname,
                review.getCreatedAt()
        );
    }
}
