package com.campusmarket.dto;

import jakarta.validation.constraints.Size;

/**
 * 取消交接的入参：原因可选，留空时由服务端补一个默认原因。
 */
public record CancelRequest(
        @Size(max = 200, message = "取消原因不能超过 200 字")
        String reason
) {
}
