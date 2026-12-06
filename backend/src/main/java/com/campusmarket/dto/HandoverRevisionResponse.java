package com.campusmarket.dto;

import com.campusmarket.entity.HandoverRevision;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 交接表单的历史版本（只增不改），按版本号倒序返回。
 */
public record HandoverRevisionResponse(
        Long id,
        Integer revisionNo,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime handoverTime,
        String place,
        String note,
        Long editedBy,
        String editedByNickname,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt
) {

    public static HandoverRevisionResponse from(HandoverRevision revision, String editedByNickname) {
        return new HandoverRevisionResponse(
                revision.getId(),
                revision.getRevisionNo(),
                revision.getHandoverTime(),
                revision.getPlace(),
                revision.getNote(),
                revision.getEditedBy(),
                editedByNickname,
                revision.getCreatedAt()
        );
    }
}
