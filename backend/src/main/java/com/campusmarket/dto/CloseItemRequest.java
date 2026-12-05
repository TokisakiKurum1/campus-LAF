package com.campusmarket.dto;

import jakarta.validation.constraints.Size;

/**
 * 关闭失物信息请求：原因可选，不填时记为「发布者主动关闭」。
 */
public record CloseItemRequest(
        @Size(max = 200, message = "关闭原因不能超过 200 字")
        String reason
) {
}
