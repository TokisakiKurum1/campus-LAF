package com.campusmarket.security;

import com.campusmarket.common.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * 未认证访问受保护资源时返回 401 + {@code {code: 40101}}。
 *
 * <p>替换 Spring Security 默认的登录页跳转——前后端分离下跳 HTML 没有意义，
 * 前端只认 JSON 里的 code。</p>
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException, ServletException {
        SecurityResponseWriter.write(response, objectMapper, ErrorCode.UNAUTHORIZED);
    }
}
