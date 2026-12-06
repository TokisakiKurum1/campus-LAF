package com.campusmarket.service.impl;

import com.campusmarket.ai.AiClient;
import com.campusmarket.dto.AiInsightResponse;
import com.campusmarket.dto.StatsResponse;
import com.campusmarket.service.AiInsightService;
import com.campusmarket.service.StatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 看板简报实现。
 *
 * <p>三点约束：</p>
 * <ol>
 *   <li>数字全部来自 {@link StatsService}，提示词里逐项列出，并要求模型"不得新增数字"；</li>
 *   <li>失败或未启用时返回规则拼出的兜底文案，看板永远有内容；</li>
 *   <li>结果缓存 10 分钟，看板刷新不会每次都打模型。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiInsightServiceImpl implements AiInsightService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_SUMMARY = 300;

    private static final String SYSTEM_PROMPT = """
            你是校园失物招领系统的数据简报助手。只输出一个 JSON 对象，不要解释、不要代码块。
            JSON 结构：{"summary":"三句话以内的中文简报"}
            硬性要求：
            1. 只能使用用户给出的数字，绝对不要新增、推算或编造任何数字；
            2. 每句话不超过 40 字，总长度不超过 200 字；
            3. 语气客观，不要使用感叹号，不要给运营建议。
            """;

    private final StatsService statsService;
    private final AiClient aiClient;

    private String cachedSummary;
    private String cachedAt;
    private String cachedModel;
    private long cachedUntilMillis;

    @Override
    public synchronized AiInsightResponse insight() {
        long now = System.currentTimeMillis();
        if (cachedSummary != null && now < cachedUntilMillis) {
            return new AiInsightResponse(true, cachedSummary, cachedAt, cachedModel, "缓存结果，10 分钟内不重复调用");
        }

        StatsResponse stats = statsService.overview();
        String fallback = fallback(stats);
        String nowText = LocalDateTime.now().format(TIME_FORMAT);

        if (!aiClient.available()) {
            return new AiInsightResponse(false, fallback, nowText, aiClient.model(),
                    "AI 未启用（未配置 DEEPSEEK_API_KEY），以下为规则简报");
        }

        Optional<String> answer = aiClient.chatJson(SYSTEM_PROMPT, buildUserPrompt(stats));
        if (answer.isEmpty()) {
            return new AiInsightResponse(false, fallback, nowText, aiClient.model(),
                    "AI 暂时不可用，以下为规则简报");
        }
        Optional<JsonNode> parsed = aiClient.parseJson(answer.get());
        if (parsed.isEmpty()) {
            return new AiInsightResponse(false, fallback, nowText, aiClient.model(),
                    "AI 返回格式异常，以下为规则简报");
        }
        JsonNode summaryNode = parsed.get().get("summary");
        String summary = summaryNode == null || summaryNode.isNull() ? "" : summaryNode.asText().trim();
        if (summary.isEmpty()) {
            return new AiInsightResponse(false, fallback, nowText, aiClient.model(),
                    "AI 没有返回内容，以下为规则简报");
        }
        if (summary.length() > MAX_SUMMARY) {
            summary = summary.substring(0, MAX_SUMMARY) + "…";
        }

        cachedSummary = summary;
        cachedAt = nowText;
        cachedModel = aiClient.model();
        cachedUntilMillis = now + CACHE_TTL.toMillis();
        log.info("[AI] 看板简报已更新：{}", summary);
        return new AiInsightResponse(true, summary, cachedAt, cachedModel, "由 DeepSeek 生成，数字来自实时统计");
    }

    private static String buildUserPrompt(StatsResponse stats) {
        String itemStatus = joinBuckets(stats.itemStatus());
        String claimStatus = joinBuckets(stats.claimStatus());
        String byCategory = stats.byCategory().stream()
                .limit(3)
                .map(bucket -> bucket.label() + " " + bucket.value())
                .collect(Collectors.joining("，"));
        String last7 = stats.last7Days().stream()
                .map(point -> point.date() + " " + point.value())
                .collect(Collectors.joining("，"));
        long last7Total = stats.last7Days().stream().mapToLong(StatsResponse.DailyPoint::value).sum();

        return """
                请根据以下真实数字写一段简报：
                信息总数：%d
                公开信息数：%d
                认领单总数：%d
                用户总数：%d
                信息状态分布：%s
                认领单状态分布：%s
                分类前三：%s
                近 7 天每日新增：%s
                近 7 天新增合计：%d
                """.formatted(stats.totalItems(), stats.publicItems(), stats.totalClaims(), stats.totalUsers(),
                itemStatus, claimStatus,
                byCategory.isEmpty() ? "暂无数据" : byCategory,
                last7, last7Total);
    }

    private static String joinBuckets(List<StatsResponse.Bucket> buckets) {
        return buckets.stream()
                .filter(bucket -> bucket.value() > 0)
                .map(bucket -> bucket.label() + " " + bucket.value())
                .collect(Collectors.joining("，"));
    }

    private static String fallback(StatsResponse stats) {
        long last7 = stats.last7Days().stream().mapToLong(StatsResponse.DailyPoint::value).sum();
        String topCategory = stats.byCategory().isEmpty()
                ? "暂无分类数据"
                : stats.byCategory().get(0).label() + " 最多，共 " + stats.byCategory().get(0).value() + " 条";
        long pending = stats.itemStatus().stream()
                .filter(bucket -> "PENDING_REVIEW".equals(bucket.key()))
                .mapToLong(StatsResponse.Bucket::value)
                .findFirst().orElse(0L);
        return "当前共有 " + stats.totalItems() + " 条信息，其中公开 " + stats.publicItems() + " 条，待审核 "
                + pending + " 条；认领单 " + stats.totalClaims() + " 单；近 7 天新增 " + last7 + " 条，"
                + topCategory + "。";
    }
}
