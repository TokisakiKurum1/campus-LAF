package com.campus.laf.dto;

import com.campus.laf.entity.LostItem;

import java.time.LocalDateTime;

/**
 * 失物招领信息的响应体（枚举同时返回编码与中文标签）
 */
public record ItemResponse(
        Long id,
        String title,
        String type,
        String typeLabel,
        String category,
        String categoryLabel,
        String description,
        String location,
        LocalDateTime eventTime,
        String contactName,
        String contactPhone,
        String status,
        String statusLabel,
        String imageUrl,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static ItemResponse from(LostItem item) {
        return new ItemResponse(
                item.getId(),
                item.getTitle(),
                item.getType().name(),
                item.getType().getLabel(),
                item.getCategory().name(),
                item.getCategory().getLabel(),
                item.getDescription(),
                item.getLocation(),
                item.getEventTime(),
                item.getContactName(),
                item.getContactPhone(),
                item.getStatus().name(),
                item.getStatus().getLabel(),
                item.getImageUrl(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
