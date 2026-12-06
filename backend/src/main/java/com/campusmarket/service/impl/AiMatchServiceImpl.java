package com.campusmarket.service.impl;

import com.campusmarket.ai.AiClient;
import com.campusmarket.ai.PiiMasker;
import com.campusmarket.dto.AiMatchResponse;
import com.campusmarket.entity.AiMatch;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AiMatchRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.service.AiMatchService;
import com.campusmarket.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 撮合实现：规则召回 + 模型打分。
 *
 * <p>两个刻意的限制：</p>
 * <ol>
 *   <li>召回条件收得很紧（相反类型 + 同分类或同地点 + 45 天），候选最多 8 条，
 *       既省 token，也避免把无关信息塞给模型导致误报；</li>
 *   <li>只有分数 ≥ {@link #MATCH_THRESHOLD} 才落库并通知，宁可漏报不打扰。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiMatchServiceImpl implements AiMatchService {

    private static final Set<String> PUBLIC_STATUSES = Set.of("PUBLISHED", "CLAIMING");
    private static final int CANDIDATE_LIMIT = 8;
    private static final int MATCH_THRESHOLD = 65;
    private static final int MAX_NOTICE = 3;
    private static final int RECALL_DAYS = 45;
    private static final int MAX_TEXT = 120;

    private static final String SYSTEM_PROMPT = """
            你是校园失物招领系统的信息匹配助手。判断"寻物启事"与"失物招领"是否可能是同一件物品。
            只输出一个 JSON 对象，不要解释、不要代码块。
            JSON 结构：{"matches":[{"id":12,"score":85,"reason":"不超过30字的理由"}]}
            评分标准：种类、颜色、地点、时间都吻合 → 80-100；部分吻合 → 60-79；只是同类别 → 40-59；
            明显不是同一件 → 0-39。没有把握就降低分数，不要把无关信息评成高相似度。
            """;

    private final ItemRepository itemRepository;
    private final AiMatchRepository aiMatchRepository;
    private final MessageService messageService;
    private final AiClient aiClient;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;

    @Override
    @Transactional
    public void matchPublished(Long itemId) {
        if (!aiClient.available()) {
            return;
        }
        Item item = itemRepository.findById(itemId).orElse(null);
        if (item == null || !PUBLIC_STATUSES.contains(item.getStatus())) {
            return;
        }
        List<Item> candidates = itemRepository.findMatchCandidates(
                itemId, item.getType(), item.getCategoryId(), item.getLocationId(),
                LocalDateTime.now().minusDays(RECALL_DAYS), PageRequest.of(0, CANDIDATE_LIMIT));
        if (candidates.isEmpty()) {
            return;
        }

        Map<Long, Item> candidateById = candidates.stream()
                .collect(Collectors.toMap(Item::getId, candidate -> candidate, (left, right) -> left));
        Map<Long, String> categoryNames = categoryNames();
        Map<Long, String> locationNames = locationNames();

        String userPrompt = buildUserPrompt(item, candidates, categoryNames, locationNames);
        Optional<String> answer = aiClient.chatJson(SYSTEM_PROMPT, userPrompt);
        if (answer.isEmpty()) {
            return;
        }
        Optional<JsonNode> parsed = aiClient.parseJson(answer.get());
        if (parsed.isEmpty()) {
            return;
        }
        JsonNode matches = parsed.get().get("matches");
        if (matches == null || !matches.isArray()) {
            return;
        }

        int saved = 0;
        for (JsonNode node : matches) {
            if (saved >= MAX_NOTICE) {
                break;
            }
            JsonNode idNode = node.get("id");
            if (idNode == null || idNode.isNull()) {
                continue;
            }
            Item candidate = candidateById.get(idNode.asLong());
            if (candidate == null) {
                continue;
            }
            int score = clampScore(node.get("score"));
            if (score < MATCH_THRESHOLD) {
                continue;
            }
            if (aiMatchRepository.existsByItemIdAndMatchedItemId(itemId, candidate.getId())) {
                continue;
            }
            AiMatch match = new AiMatch();
            match.setItemId(itemId);
            match.setMatchedItemId(candidate.getId());
            match.setScore(score);
            match.setReason(truncate(text(node.get("reason")), 200));
            aiMatchRepository.save(match);
            notifyPublishers(item, candidate, score);
            saved++;
        }
        if (saved > 0) {
            log.info("[AI] 撮合完成：itemId={}，命中 {} 条", itemId, saved);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiMatchResponse> similarTo(Long itemId) {
        Item item = itemRepository.findById(itemId).orElse(null);
        if (item == null || !PUBLIC_STATUSES.contains(item.getStatus())) {
            return List.of();
        }
        Map<Long, Integer> scoreByItem = new LinkedHashMap<>();
        Map<Long, String> reasonByItem = new HashMap<>();
        for (AiMatch match : aiMatchRepository.findByItemIdOrderByScoreDescIdAsc(itemId)) {
            merge(scoreByItem, reasonByItem, match.getMatchedItemId(), match.getScore(), match.getReason());
        }
        for (AiMatch match : aiMatchRepository.findByMatchedItemIdOrderByScoreDescIdAsc(itemId)) {
            merge(scoreByItem, reasonByItem, match.getItemId(), match.getScore(), match.getReason());
        }
        if (scoreByItem.isEmpty()) {
            return List.of();
        }
        Map<Long, Item> items = itemRepository.findAllById(scoreByItem.keySet()).stream()
                .collect(Collectors.toMap(Item::getId, other -> other, (left, right) -> left));
        List<AiMatchResponse> responses = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : scoreByItem.entrySet()) {
            Item other = items.get(entry.getKey());
            if (other == null || !PUBLIC_STATUSES.contains(other.getStatus())) {
                continue;
            }
            responses.add(new AiMatchResponse(other.getId(), other.getTitle(), other.getType(),
                    other.getStatus(), entry.getValue(), reasonByItem.get(entry.getKey())));
        }
        responses.sort(Comparator.comparingInt(AiMatchResponse::score).reversed());
        return responses.size() <= 6 ? responses : responses.subList(0, 6);
    }

    private void notifyPublishers(Item item, Item candidate, int score) {
        String title = "AI 找到可能相关的信息";
        messageService.notify(item.getPublisherId(), "SYSTEM", title,
                truncate("你发布的《" + item.getTitle() + "》与《" + candidate.getTitle()
                        + "》可能相关（相似度 " + score + "%），点击查看对方信息。", 300),
                "ITEM", candidate.getId());
        if (!candidate.getPublisherId().equals(item.getPublisherId())) {
            messageService.notify(candidate.getPublisherId(), "SYSTEM", title,
                    truncate("《" + candidate.getTitle() + "》与新发布的《" + item.getTitle()
                            + "》可能相关（相似度 " + score + "%），点击查看对方信息。", 300),
                    "ITEM", item.getId());
        }
    }

    private static void merge(Map<Long, Integer> scores, Map<Long, String> reasons,
                              Long otherId, Integer score, String reason) {
        int value = score == null ? 0 : score;
        if (!scores.containsKey(otherId) || scores.get(otherId) < value) {
            scores.put(otherId, value);
            reasons.put(otherId, reason);
        }
    }

    private String buildUserPrompt(Item item, List<Item> candidates,
                                   Map<Long, String> categoryNames, Map<Long, String> locationNames) {
        String self = describe(item, categoryNames, locationNames);
        String others = candidates.stream()
                .map(candidate -> "id=" + candidate.getId() + " | " + describe(candidate, categoryNames, locationNames))
                .collect(Collectors.joining("\n"));
        return """
                新发布的信息：
                %s

                候选信息：
                %s

                请判断新发布的信息与哪些候选可能是同一件物品，给出 0-100 的分数与理由。
                对每个候选给出分数也可以，但只输出你认为相关的条目；没有相关条目就返回 {"matches":[]}。
                """.formatted(self, others);
    }

    private String describe(Item item, Map<Long, String> categoryNames, Map<Long, String> locationNames) {
        String typeLabel = "LOST".equals(item.getType()) ? "寻物启事" : "失物招领";
        String eventTime = item.getEventTime() == null ? "时间未知" : item.getEventTime().toString();
        return "类型=" + typeLabel
                + " | 标题=" + PiiMasker.mask(item.getTitle())
                + " | 分类=" + categoryNames.getOrDefault(item.getCategoryId(), "未分类")
                + " | 地点=" + locationNames.getOrDefault(item.getLocationId(), "未指定")
                + " | 发生时间=" + eventTime
                + " | 描述=" + truncate(PiiMasker.mask(item.getDescription()), MAX_TEXT);
    }

    private Map<Long, String> categoryNames() {
        return categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (left, right) -> left));
    }

    private Map<Long, String> locationNames() {
        return locationRepository.findAll().stream()
                .collect(Collectors.toMap(Location::getId, Location::getName, (left, right) -> left));
    }

    private static int clampScore(JsonNode node) {
        if (node == null || node.isNull()) {
            return 0;
        }
        int value = (int) Math.round(node.asDouble(0));
        return Math.max(0, Math.min(100, value));
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? "" : node.asText();
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
