package com.campusmarket.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 前端模板安全：用户输入只能用双花括号文本插值，禁止 v-html / innerHTML 直出。
 */
class FrontendTemplateSafetyTest {

    private static final Path FRONTEND_SRC = Path.of("..", "frontend", "src");

    @Test
    @DisplayName("frontend/src 下不存在 v-html 或 innerHTML")
    void frontendDoesNotRenderRawHtml() throws IOException {
        assumeTrue(Files.isDirectory(FRONTEND_SRC), "前端目录不存在，跳过");

        List<String> hits = new ArrayList<>();
        try (Stream<Path> files = Files.walk(FRONTEND_SRC)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (!(name.endsWith(".vue") || name.endsWith(".js") || name.endsWith(".html"))) {
                    continue;
                }
                String text = Files.readString(file, StandardCharsets.UTF_8);
                if (text.contains("v-html")) {
                    hits.add(file + " -> v-html");
                }
                if (text.contains("innerHTML")) {
                    hits.add(file + " -> innerHTML");
                }
            }
        }
        assertTrue(hits.isEmpty(), "发现不安全的 HTML 直出：" + hits);
    }
}
