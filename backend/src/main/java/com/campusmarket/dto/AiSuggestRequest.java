package com.campusmarket.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 分类建议请求：只需要类型 + 标题/描述，服务端不落库。
 */
public record AiSuggestRequest(
        @Pattern(regexp = "LOST|FOUND", message = "类型只能是 LOST 或 FOUND")
        String type,

        @Size(max = 80, message = "标题不能超过 80 字")
        String title,

        @Size(max = 1000, message = "描述不能超过 1000 字")
        String description
) {
}
