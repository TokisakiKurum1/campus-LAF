package com.campusmarket.security;

import com.campusmarket.common.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * 已认证但权限不足时返回 403 + {@code {code: 40301}}。
 *
 * <p>由 {@code @PreAuthorize} 拒绝时触发，Controller 里不写任何 if 判断。</p>
 */
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(RestAccessDeniedHandler.class);

    private final ObjectMapper objectMapper;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException, ServletException {
        // 被拒绝的访问要留痕：只记方法与路径，不记请求体（可能含个人信息）
        log.warn("[Security] 权限被拒绝：method={}，uri={}，原因={}",
                request.getMethod(), request.getRequestURI(), accessDeniedException.getMessage());
        SecurityResponseWriter.write(response, objectMapper, ErrorCode.FORBIDDEN);
    }
}
