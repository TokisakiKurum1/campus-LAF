package com.campusmarket.dto;

import com.campusmarket.entity.Handover;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 交接表单当前版本视图。
 *
 * <p>{@code filled=false} 表示双方还没有约定过，此时其余业务字段为 null；
 * 前端据此显示「还没约定交接」而不是把空值当成真实约定。</p>
 */
public record HandoverResponse(
        Long id,
        Long claimId,
        boolean filled,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime handoverTime,
        String place,
        String note,
        Long updatedBy,
        String updatedByNickname,
        Integer version,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime updatedAt
) {

    /** 未填写时的空视图：仍然返回 claimId，前端不必判空整个对象。 */
    public static HandoverResponse empty(Long claimId) {
        return new HandoverResponse(null, claimId, false, null, null, null, null, null, null, null, null);
    }

    public static HandoverResponse from(Handover handover, String updatedByNickname) {
        return new HandoverResponse(
                handover.getId(),
                handover.getClaimId(),
                true,
                handover.getHandoverTime(),
                handover.getPlace(),
                handover.getNote(),
                handover.getUpdatedBy(),
                updatedByNickname,
                handover.getVersion(),
                handover.getCreatedAt(),
                handover.getUpdatedAt()
        );
    }
}
