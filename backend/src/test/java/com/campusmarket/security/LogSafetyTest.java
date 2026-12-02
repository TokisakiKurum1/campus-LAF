package com.campusmarket.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 日志纪律的静态守卫：不允许把口令或令牌拼进日志语句，日志格式必须带 requestId。
 *
 * <p>这类规则靠代码评审很容易漏，改成测试后每次构建都会兜底。</p>
 */
class LogSafetyTest {

    private static final Path MAIN_SOURCES = Path.of("src/main/java");
    private static final Path LOGBACK_CONFIG = Path.of("src/main/resources/logback-spring.xml");

    @Test
    @DisplayName("主代码里的日志语句不含 password / token")
    void logStatementsNeverMentionPasswordOrToken() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN_SOURCES)) {
            files.filter(path -> path.toString().endsWith(".java"))
                    .forEach(path -> collectOffenders(path, offenders));
        }
        assertThat(offenders)
                .as("日志语句里出现了口令或令牌相关内容：%s", offenders)
                .isEmpty();
    }

    @Test
    @DisplayName("logback 配置打印 requestId，且不配置任何会落盘口令的 Appender 参数")
    void logbackPatternCarriesRequestId() throws IOException {
        String config = Files.readString(LOGBACK_CONFIG, StandardCharsets.UTF_8);
        assertThat(config).contains("%X{requestId");
        assertThat(config.toLowerCase(Locale.ROOT)).doesNotContain("password");
    }

    private static void collectOffenders(Path file, List<String> offenders) {
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String lower = lines.get(i).toLowerCase(Locale.ROOT);
                if (!lower.contains("log.")) {
                    continue;
                }
                if (lower.contains("password") || lower.contains("token")) {
                    offenders.add(file + ":" + (i + 1) + " " + lines.get(i).trim());
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("读取源码失败：" + file, ex);
        }
    }
}
