package com.campusmarket.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * DeepSeek 对话模型的最小客户端。
 *
 * <p>设计取舍：</p>
 * <ol>
 *   <li><b>默认不可用也不影响主流程</b>：未配置 key、开关关闭、网络失败、返回非 200、JSON 解析失败，
 *       一律返回 {@link Optional#empty()}，调用方自行走规则降级，绝不把 AI 故障变成接口 500；</li>
 *   <li><b>只用 JDK HttpClient</b>：不额外引入 WebClient/RestTemplate 依赖，也不占用 Tomcat 线程池之外的资源；</li>
 *   <li><b>强制 JSON 输出</b>：请求里带 {@code response_format=json_object}，提示词里再强调一次，
 *       解析前还会剥掉模型偶尔加上的 ```json 代码块围栏；</li>
 *   <li><b>超时固定</b>：默认 20 秒，超时直接降级，保证页面不会被拖住。</li>
 * </ol>
 */
@Slf4j
@Component
public class AiClient {

    private static final String DEFAULT_BASE_URL = "https://api.deepseek.com";
    private static final int MAX_LOGGED_BODY = 200;

    private final boolean enabled;
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final int maxTokens;
    private final Duration timeout;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AiClient(@Value("${app.ai.enabled:true}") boolean enabled,
                    @Value("${app.ai.api-key:}") String apiKey,
                    @Value("${app.ai.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl,
                    @Value("${app.ai.model:deepseek-chat}") String model,
                    @Value("${app.ai.max-tokens:800}") int maxTokens,
                    @Value("${app.ai.timeout-seconds:20}") int timeoutSeconds,
                    ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.baseUrl = (baseUrl == null || baseUrl.isBlank()) ? DEFAULT_BASE_URL : stripTrailingSlash(baseUrl.trim());
        this.model = model;
        this.maxTokens = maxTokens;
        this.timeout = Duration.ofSeconds(Math.max(3, timeoutSeconds));
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /** 开关打开且配置了 key 才算可用；每次调用前判断，便于运行期改配置后无需重建 Bean。 */
    public boolean available() {
        return enabled && !apiKey.isEmpty();
    }

    public String model() {
        return model;
    }

    /**
     * 发一次对话请求，要求模型只输出 JSON 对象。
     *
     * @return 模型返回的 JSON 文本（可能被清理过代码块围栏）；任何失败都返回 empty
     */
    public Optional<String> chatJson(String systemPrompt, String userPrompt) {
        if (!available()) {
            return Optional.empty();
        }
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)),
                    "temperature", 0.2,
                    "max_tokens", maxTokens,
                    "stream", false,
                    "response_format", Map.of("type", "json_object")));

            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("[AI] 调用未成功：status={}，body={}", response.statusCode(), truncate(response.body()));
                return Optional.empty();
            }
            JsonNode choices = objectMapper.readTree(response.body()).get("choices");
            if (choices == null || !choices.isArray() || choices.isEmpty()) {
                log.warn("[AI] 响应缺少 choices，按不可用处理");
                return Optional.empty();
            }
            JsonNode content = choices.get(0).get("message") == null ? null : choices.get(0).get("message").get("content");
            if (content == null || content.asText().isBlank()) {
                log.warn("[AI] 响应内容为空，按不可用处理");
                return Optional.empty();
            }
            return Optional.of(stripCodeFence(content.asText()));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("[AI] 调用被中断，降级处理");
            return Optional.empty();
        } catch (Exception ex) {
            // 网络、超时、鉴权、JSON 结构变化都落到这里：只记日志，不影响业务
            log.warn("[AI] 调用异常，降级处理：{}", ex.toString());
            return Optional.empty();
        }
    }

    /** 解析模型返回的 JSON；解析失败返回 empty，调用方降级。 */
    public Optional<JsonNode> parseJson(String text) {
        try {
            return Optional.of(objectMapper.readTree(stripCodeFence(text)));
        } catch (Exception ex) {
            log.warn("[AI] 返回内容不是合法 JSON，降级处理：{}", truncate(text));
            return Optional.empty();
        }
    }

    private static String stripCodeFence(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstBrace = trimmed.indexOf('{');
            int lastBrace = trimmed.lastIndexOf('}');
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                return trimmed.substring(firstBrace, lastBrace + 1);
            }
        }
        return trimmed;
    }

    private static String truncate(String body) {
        if (body == null) {
            return "";
        }
        return body.length() <= MAX_LOGGED_BODY ? body : body.substring(0, MAX_LOGGED_BODY) + "...";
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
