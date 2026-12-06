package com.campusmarket.service;

import com.campusmarket.dto.AiCheckResponse;

/**
 * 审核预检：规则命中 + 模型风险评估。
 *
 * <p>结果只做提示，不改变任何状态；审核员看到的是"建议 + 依据"，最终决定仍由人做出。</p>
 */
public interface AiCheckService {

    AiCheckResponse check(Long itemId);
}
