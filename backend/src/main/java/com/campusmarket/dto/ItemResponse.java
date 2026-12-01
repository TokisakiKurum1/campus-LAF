package com.campusmarket.dto;

import com.campusmarket.entity.Item;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 失物信息的对外视图。
 *
 * <p>只列前端需要的字段；实体不直接出 Service，避免把 {@code version}、
 * {@code rejectReason} 之类的内部字段顺带暴露出去。</p>
 */
public record ItemResponse(
        Long id,
        Long publisherId,
        String type,
        Long categoryId,
        Long locationId,
        String title,
        String description,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime eventTime,
        String contactName,
        String contactPhone,
        String status,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime updatedAt
) {

    public static ItemResponse from(Item item) {
        return new ItemResponse(
                item.getId(),
                item.getPublisherId(),
                item.getType(),
                item.getCategoryId(),
                item.getLocationId(),
                item.getTitle(),
                item.getDescription(),
                item.getEventTime(),
                item.getContactName(),
                item.getContactPhone(),
                item.getStatus(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
