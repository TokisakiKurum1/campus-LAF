package com.campusmarket.service;

import com.campusmarket.dto.AiSuggestResponse;

/**
 * 发布页的 AI 分类建议：根据标题/描述推荐分类与地点。
 *
 * <p>只做建议，不写库；用户点"应用"后仍走原有的发布校验。</p>
 */
public interface AiSuggestionService {

    /**
     * @param type        LOST / FOUND，可空
     * @param title       标题（可空，但标题与描述不能同时为空）
     * @param description 描述（可空）
     */
    AiSuggestResponse suggest(String type, String title, String description);
}
