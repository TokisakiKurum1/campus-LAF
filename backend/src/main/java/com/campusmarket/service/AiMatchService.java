package com.campusmarket.service;

import com.campusmarket.dto.AiMatchResponse;

import java.util.List;

/**
 * 失物 / 招领自动撮合。
 *
 * <p>信息审核通过后异步执行：先用规则召回候选（相反类型、同分类或同地点、近 45 天），
 * 再让模型逐条打分，只有超过阈值的才落库并给双方发站内消息。</p>
 */
public interface AiMatchService {

    /** 信息变为公开后调用；AI 不可用或没有候选时静默返回。 */
    void matchPublished(Long itemId);

    /** 某条信息的"可能相关"列表，只返回仍然公开的对端信息。 */
    List<AiMatchResponse> similarTo(Long itemId);
}
