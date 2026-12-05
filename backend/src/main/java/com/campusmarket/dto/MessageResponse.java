package com.campusmarket.dto;

import com.campusmarket.entity.Message;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 站内消息响应。
 */
public record MessageResponse(
        Long id,
        String type,
        String title,
        String body,
        String refType,
        Long refId,
        boolean read,
        String createdAt
) {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getType(),
                message.getTitle(),
                message.getBody(),
                message.getRefType(),
                message.getRefId(),
                message.getReadAt() != null,
                message.getCreatedAt() == null ? null : message.getCreatedAt().format(FORMATTER)
        );
    }
}
