package com.campusmarket.service.impl;

import com.campusmarket.ai.AiClient;
import com.campusmarket.ai.PiiMasker;
import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.AiCheckResponse;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.AiCheckService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 审核预检实现。
 *
 * <p>分两层：</p>
 * <ol>
 *   <li><b>规则层永远可用</b>：手机号、学号、敏感词、过短文案——这些是确定的，不依赖模型；</li>
 *   <li><b>模型层可降级</b>：把脱敏后的标题/描述交给模型判断风险等级与建议动作，
 *       失败时只返回规则结论，审核流程不受影响。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiCheckServiceImpl implements AiCheckService {

    private static final int MAX_TEXT = 300;
    private static final Set<String> SENSITIVE_WORDS = Set.of(
            "代写", "贷款", "刷单", "博彩", "赌博", "加微信", "微信号", "QQ", "出售", "收购", "转账", "付费", "招聘");

    private static final String SYSTEM_PROMPT = """
            你是校园失物招领系统的内容审核助手。只输出一个 JSON 对象，不要解释、不要代码块。
            JSON 结构：{"riskLevel":"LOW|MEDIUM|HIGH","suggestedAction":"APPROVE|REVIEW|REJECT",
            "reasons":["不超过3条，每条不超过30字"],"advice":"给审核员的不超过60字的建议"}
            判断标准：包含联系方式、学号等个人信息 → MEDIUM；包含广告、代写、刷单、贷款等与失物无关内容 → HIGH；
            正常的寻物/招领描述 → LOW。不要臆测描述里没有的信息。
            """;

    private final ItemRepository itemRepository;
    private final AiClient aiClient;

    @Override
    @Transactional(readOnly = true)
    public AiCheckResponse check(Long itemId) {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        String title = item.getTitle() == null ? "" : item.getTitle();
        String description = item.getDescription() == null ? "" : item.getDescription();
        String fullText = title + "\n" + description;

        List<String> ruleHits = ruleHits(title, description, fullText);
        boolean sensitive = ruleHits.stream().anyMatch(hit -> hit.startsWith("包含敏感词"));
        boolean personal = ruleHits.stream().anyMatch(hit -> hit.startsWith("描述含"));
        String ruleRisk = sensitive ? "HIGH" : (personal ? "MEDIUM" : "LOW");
        String ruleAction = switch (ruleRisk) {
            case "HIGH" -> "REJECT";
            case "MEDIUM" -> "REVIEW";
            default -> "APPROVE";
        };

        if (!aiClient.available()) {
            return new AiCheckResponse(itemId, false, ruleRisk, ruleAction,
                    ruleAdvice(ruleHits, ruleRisk), List.of(), ruleHits);
        }

        String userPrompt = """
                标题：%s
                描述：%s
                规则命中项：%s
                请判断这条待审核信息是否存在风险。
                """.formatted(truncate(PiiMasker.mask(title)), truncate(PiiMasker.mask(description)),
                ruleHits.isEmpty() ? "无" : String.join("；", ruleHits));

        Optional<String> answer = aiClient.chatJson(SYSTEM_PROMPT, userPrompt);
        if (answer.isEmpty()) {
            return new AiCheckResponse(itemId, false, ruleRisk, ruleAction,
                    ruleAdvice(ruleHits, ruleRisk) + "（AI 暂时不可用，以上为规则判断）", List.of(), ruleHits);
        }
        Optional<JsonNode> parsed = aiClient.parseJson(answer.get());
        if (parsed.isEmpty()) {
            return new AiCheckResponse(itemId, false, ruleRisk, ruleAction,
                    ruleAdvice(ruleHits, ruleRisk) + "（AI 返回格式异常，以上为规则判断）", List.of(), ruleHits);
        }

        JsonNode root = parsed.get();
        String riskLevel = normalizeRisk(text(root.get("riskLevel")), ruleRisk);
        String suggestedAction = normalizeAction(text(root.get("suggestedAction")), ruleAction);
        String advice = text(root.get("advice"));
        List<String> reasons = new ArrayList<>();
        JsonNode reasonsNode = root.get("reasons");
        if (reasonsNode != null && reasonsNode.isArray()) {
            for (JsonNode node : reasonsNode) {
                String reason = text(node);
                if (!reason.isBlank() && reasons.size() < 3) {
                    reasons.add(reason);
                }
            }
        }
        if (riskLevel.equals("HIGH") && "APPROVE".equals(suggestedAction)) {
            // 风险高却建议通过属于自相矛盾，按更保守的一侧收敛
            suggestedAction = "REVIEW";
        }
        log.info("[AI] 审核预检：itemId={}，规则风险={}，模型风险={}，建议={}", itemId, ruleRisk, riskLevel, suggestedAction);
        return new AiCheckResponse(itemId, true, riskLevel, suggestedAction,
                advice.isBlank() ? ruleAdvice(ruleHits, riskLevel) : advice, reasons, ruleHits);
    }

    private static List<String> ruleHits(String title, String description, String fullText) {
        List<String> hits = new ArrayList<>();
        List<String> phones = PiiMasker.phones(fullText);
        if (!phones.isEmpty()) {
            hits.add("描述含手机号（已脱敏）：" + PiiMasker.tail(phones.get(0)));
        }
        List<String> studentNumbers = PiiMasker.studentNumbers(fullText);
        if (!studentNumbers.isEmpty()) {
            hits.add("描述含疑似学号（已脱敏）：" + PiiMasker.tail(studentNumbers.get(0)));
        }
        List<String> words = SENSITIVE_WORDS.stream().filter(fullText::contains).sorted().toList();
        if (!words.isEmpty()) {
            hits.add("包含敏感词：" + String.join("、", words));
        }
        if (title.strip().length() < 4) {
            hits.add("标题过短，难以辨认物品");
        }
        if (description.strip().length() < 10) {
            hits.add("描述过短，认领时难以核验");
        }
        return hits;
    }

    private static String ruleAdvice(List<String> ruleHits, String riskLevel) {
        if (ruleHits.isEmpty()) {
            return "未发现明显风险，可按常规审核。";
        }
        return switch (riskLevel) {
            case "HIGH" -> "命中敏感内容，建议直接驳回并说明原因。";
            case "MEDIUM" -> "含个人信息，建议脱敏后通过，或要求发布者修改。";
            default -> "存在轻微提示项，人工确认后即可通过。";
        };
    }

    private static String normalizeRisk(String value, String fallback) {
        String upper = value == null ? "" : value.trim().toUpperCase();
        return switch (upper) {
            case "LOW", "MEDIUM", "HIGH" -> upper;
            default -> fallback;
        };
    }

    private static String normalizeAction(String value, String fallback) {
        String upper = value == null ? "" : value.trim().toUpperCase();
        return switch (upper) {
            case "APPROVE", "REVIEW", "REJECT" -> upper;
            default -> fallback;
        };
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? "" : truncate(node.asText());
    }

    private static String truncate(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= MAX_TEXT ? value : value.substring(0, MAX_TEXT) + "…";
    }
}
