package com.campusmarket.dto;

import java.util.List;

/**
 * 审核预检结果：规则命中 + 模型风险评估。
 *
 * <p>定位是"给审核员的第二双眼睛"：命中项只做提示，最终通过/驳回仍由人决定，
 * 因此这里不提供任何自动改状态的入口。</p>
 *
 * @param riskLevel       LOW / MEDIUM / HIGH；AI 不可用时按规则命中数推断
 * @param suggestedAction APPROVE / REVIEW / REJECT；仅建议，不代表已处理
 * @param ruleHits        规则命中项（手机号、学号、敏感词等），即使 AI 不可用也始终返回
 */
public record AiCheckResponse(
        long itemId,
        boolean available,
        String riskLevel,
        String suggestedAction,
        String advice,
        List<String> reasons,
        List<String> ruleHits
) {
}
