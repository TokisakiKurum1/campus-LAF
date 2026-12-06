package com.campusmarket.service;

import com.campusmarket.dto.AiInsightResponse;

/**
 * 看板 AI 简报：把真实统计数字交给模型写成三句话。
 *
 * <p>数字必须先由 {@code StatsService} 聚合，模型只负责措辞；
 * 提示词明确要求"不得新增数字"，并做 10 分钟缓存，避免反复调用。</p>
 */
public interface AiInsightService {

    AiInsightResponse insight();
}
