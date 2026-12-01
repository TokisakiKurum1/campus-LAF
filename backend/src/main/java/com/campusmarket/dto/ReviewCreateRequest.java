package com.campusmarket.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 提交评价的请求体。
 */
public record ReviewCreateRequest(

        @NotNull(message = "评分不能为空")
        @Min(value = 1, message = "评分必须是 1 到 5 之间的整数")
        @Max(value = 5, message = "评分必须是 1 到 5 之间的整数")
        Integer rating,

        @Size(max = 200, message = "评价内容不能超过 200 字")
        String content
) {
}
