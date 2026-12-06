package com.campusmarket.dto;

import java.util.List;

/**
 * 发布页的 AI 分类建议。
 *
 * <p>{@code available=false} 表示 AI 未启用或调用失败，前端据此隐藏按钮或只展示提示，
 * 表单仍可正常提交——AI 是加速器，不是必填项。</p>
 */
public record AiSuggestResponse(
        boolean available,
        List<CategorySuggestion> categories,
        List<LocationSuggestion> locations,
        String note
) {

    /** 分类建议：confidence 为 0~1，reason 是给用户看的简短理由（已脱敏）。 */
    public record CategorySuggestion(Long id, String code, String name, double confidence, String reason) {
    }

    /** 地点建议：结构同分类。 */
    public record LocationSuggestion(Long id, String code, String name, double confidence, String reason) {
    }

    public static AiSuggestResponse unavailable(String note) {
        return new AiSuggestResponse(false, List.of(), List.of(), note);
    }
}
