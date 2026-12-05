package com.campusmarket.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量审核请求：一次最多 50 条（与文档约定一致，超出返回 40001）。
 */
public record BatchReviewRequest(
        @NotEmpty(message = "请选择至少一条待审信息")
        @Size(max = 50, message = "单次最多审核 50 条")
        List<Long> itemIds,

        /** APPROVE 或 REJECT */
        @NotNull(message = "审核动作不能为空")
        String action,

        /** 驳回时必填 */
        @Size(max = 200, message = "驳回原因不能超过 200 字")
        String reason
) {
}
