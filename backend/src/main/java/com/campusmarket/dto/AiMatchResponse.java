package com.campusmarket.dto;

/**
 * 一条"可能相关"的信息（AI 撮合结果）。
 *
 * @param score  相似度 0~100，仅用于排序与展示，不参与业务状态
 * @param reason 模型给出的匹配理由（已脱敏，可能为空）
 */
public record AiMatchResponse(
        long itemId,
        String title,
        String type,
        String status,
        int score,
        String reason
) {
}
