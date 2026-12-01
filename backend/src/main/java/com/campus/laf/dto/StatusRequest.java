package com.campus.laf.dto;

import com.campus.laf.entity.ItemStatus;
import jakarta.validation.constraints.NotNull;

/**
 * 状态流转请求
 */
public record StatusRequest(
        @NotNull(message = "状态不能为空")
        ItemStatus status
) {
}
