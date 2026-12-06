package com.campusmarket.service.impl;

import com.campusmarket.ai.AiClient;
import com.campusmarket.ai.PiiMasker;
import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.AiSuggestResponse;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.service.AiSuggestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 分类建议实现：把字典（分类/地点）塞进提示词，让模型只能从既有 code 里选，
 * 返回后再做一次"code 必须存在"的校验，避免模型编出不存在的分类。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiSuggestionServiceImpl implements AiSuggestionService {

    private static final int MAX_TEXT = 400;
    private static final double DEFAULT_CONFIDENCE = 0.6;

    private static final String SYSTEM_PROMPT = """
            你是校园失物招领系统的分类助手。你只能从用户给出的分类与地点列表里选择，不得编造。
            只输出一个 JSON 对象，不要输出解释、markdown 或代码块围栏。
            JSON 结构：
            {"categoryCode":"分类code","categoryConfidence":0.0,"categoryReason":"不超过40字的理由",
             "categoryAlternatives":["备选code"],
             "locationCode":"地点code","locationConfidence":0.0,"locationReason":"不超过40字的理由"}
            没有把握的字段填 null；confidence 是 0 到 1 的小数。
            """;

    private final AiClient aiClient;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;

    @Override
    public AiSuggestResponse suggest(String type, String title, String description) {
        String safeTitle = title == null ? "" : title.trim();
        String safeDescription = description == null ? "" : description.trim();
        if (safeTitle.isEmpty() && safeDescription.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "请先填写标题或描述，再让 AI 帮你分类");
        }
        if (!aiClient.available()) {
            return AiSuggestResponse.unavailable("AI 未启用（未配置 DEEPSEEK_API_KEY），请手动选择分类与地点");
        }

        Map<String, Category> categoriesByCode = categoryRepository
                .findAllByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .collect(Collectors.toMap(Category::getCode, item -> item, (left, right) -> left, LinkedHashMap::new));
        Map<String, Location> locationsByCode = locationRepository
                .findAllByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .collect(Collectors.toMap(Location::getCode, item -> item, (left, right) -> left, LinkedHashMap::new));
        if (categoriesByCode.isEmpty()) {
            return AiSuggestResponse.unavailable("分类字典为空，请先初始化数据");
        }

        String userPrompt = buildUserPrompt(type, safeTitle, safeDescription,
                new ArrayList<>(categoriesByCode.values()), new ArrayList<>(locationsByCode.values()));
        Optional<String> answer = aiClient.chatJson(SYSTEM_PROMPT, userPrompt);
        if (answer.isEmpty()) {
            return AiSuggestResponse.unavailable("AI 暂时不可用，请手动选择分类与地点");
        }
        Optional<JsonNode> parsed = aiClient.parseJson(answer.get());
        if (parsed.isEmpty()) {
            return AiSuggestResponse.unavailable("AI 返回格式异常，请手动选择分类与地点");
        }

        JsonNode root = parsed.get();
        List<AiSuggestResponse.CategorySuggestion> categorySuggestions = new ArrayList<>();
        addCategory(categorySuggestions, root.get("categoryCode"), root.get("categoryConfidence"),
                root.get("categoryReason"), categoriesByCode);
        JsonNode alternatives = root.get("categoryAlternatives");
        if (alternatives != null && alternatives.isArray()) {
            for (JsonNode node : alternatives) {
                addCategory(categorySuggestions, node, null, null, categoriesByCode);
            }
        }

        List<AiSuggestResponse.LocationSuggestion> locationSuggestions = new ArrayList<>();
        JsonNode locationCode = root.get("locationCode");
        if (locationCode != null && !locationCode.isNull()) {
            Location location = locationsByCode.get(locationCode.asText());
            if (location != null) {
                locationSuggestions.add(new AiSuggestResponse.LocationSuggestion(
                        location.getId(), location.getCode(), location.getName(),
                        confidence(root.get("locationConfidence")),
                        text(root.get("locationReason"))));
            }
        }

        if (categorySuggestions.isEmpty() && locationSuggestions.isEmpty()) {
            return AiSuggestResponse.unavailable("AI 没给出可靠建议，请手动选择");
        }
        log.info("[AI] 分类建议：title={}，分类命中 {} 个，地点命中 {} 个",
                safeTitle, categorySuggestions.size(), locationSuggestions.size());
        return new AiSuggestResponse(true, categorySuggestions, locationSuggestions, "由 DeepSeek 生成，仅供参考");
    }

    private void addCategory(List<AiSuggestResponse.CategorySuggestion> target, JsonNode codeNode, JsonNode confidenceNode,
                             JsonNode reasonNode, Map<String, Category> categoriesByCode) {
        if (codeNode == null || codeNode.isNull()) {
            return;
        }
        Category category = categoriesByCode.get(codeNode.asText());
        if (category == null || target.stream().anyMatch(item -> item.id().equals(category.getId()))) {
            return;
        }
        target.add(new AiSuggestResponse.CategorySuggestion(
                category.getId(), category.getCode(), category.getName(),
                confidenceNode == null ? DEFAULT_CONFIDENCE : confidence(confidenceNode),
                reasonNode == null ? "" : text(reasonNode)));
    }

    private static String buildUserPrompt(String type, String title, String description,
                                          List<Category> categories, List<Location> locations) {
        String typeLabel = switch (type == null ? "" : type.trim().toUpperCase()) {
            case "LOST" -> "寻物启事（丢了东西的人在找）";
            case "FOUND" -> "失物招领（捡到东西的人在招领）";
            default -> "未指定";
        };
        String categoryLines = categories.stream()
                .map(item -> "- " + item.getCode() + " = " + item.getName())
                .collect(Collectors.joining("\n"));
        String locationLines = locations.stream()
                .map(item -> "- " + item.getCode() + " = " + item.getName()
                        + (item.getCampusArea() == null ? "" : "（" + item.getCampusArea() + "）"))
                .collect(Collectors.joining("\n"));
        return """
                信息类型：%s
                标题：%s
                描述：%s

                可选分类（code = 名称）：
                %s

                可选地点（code = 名称）：
                %s

                请判断这条信息最可能属于哪个分类、发生在哪个地点。
                地点没有线索时 locationCode 填 null。
                """.formatted(typeLabel, truncate(PiiMasker.mask(title)), truncate(PiiMasker.mask(description)),
                categoryLines, locationLines);
    }

    private static double confidence(JsonNode node) {
        if (node == null || node.isNull()) {
            return DEFAULT_CONFIDENCE;
        }
        double value = node.asDouble(DEFAULT_CONFIDENCE);
        if (Double.isNaN(value)) {
            return DEFAULT_CONFIDENCE;
        }
        return Math.max(0.0, Math.min(1.0, value));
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
