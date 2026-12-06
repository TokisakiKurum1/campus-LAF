package com.campusmarket.dto;

/**
 * 看板 AI 简报。
 *
 * <p>{@code available=false} 时 {@code summary} 是规则拼出的兜底文案（数字仍然真实），
 * 前端需要据此提示"AI 暂时不可用，以下为规则简报"。</p>
 */
public record AiInsightResponse(
        boolean available,
        String summary,
        String generatedAt,
        String model,
        String note
) {
}
