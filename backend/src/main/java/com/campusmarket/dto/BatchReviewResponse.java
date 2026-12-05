package com.campusmarket.dto;

import java.util.List;

/**
 * 批量审核结果：成功条数 + 被跳过的 ID（状态不允许或不存在）。
 */
public record BatchReviewResponse(
        int processed,
        int skipped,
        List<Long> skippedIds
) {
}
