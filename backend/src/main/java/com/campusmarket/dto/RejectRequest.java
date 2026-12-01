package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 审核驳回入参：原因必填（需求 code 1001 → 本项目 40001）。
 */
public record RejectRequest(
        @NotBlank(message = "驳回原因不能为空")
        @Size(max = 200, message = "驳回原因最长 200 个字符")
        String reason
) {
}
