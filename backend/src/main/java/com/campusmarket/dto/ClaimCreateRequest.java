package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 发起认领的入参：必填"独有特征"，用于发布者核验是不是本人遗失的物品。
 */
public record ClaimCreateRequest(
        @NotBlank(message = "请填写物品的独有特征，便于发布者核验")
        @Size(max = 500, message = "独有特征不能超过 500 字")
        String featureDesc
) {
}
