package com.campusmarket.security;

import com.campusmarket.common.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * 普通请求体大小限制（默认 100KB）。
 *
 * <p>为什么不用 {@code spring.servlet.multipart.*}：那组配置只管 multipart；
 * JSON 请求体默认没有上限，一个超大 body 就能让服务端先分配内存再解析。
 * 这里在进入业务与安全过滤链之前按 Content-Length 直接拒绝，成本是一次头部读取。</p>
 *
 * <p>multipart 请求直接放行：图片上传有自己的 2MB 业务校验（UploadServiceImpl），
 * 而容器层 {@code spring.servlet.multipart.max-file-size} 仍是 10MB 兜底，
 * 保证超限时能返回统一的 10008 而不是连接被粗暴掐断。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RequestBodySizeLimitFilter extends OncePerRequestFilter {

    private final long maxBytes;
    private final ObjectMapper objectMapper;

    public RequestBodySizeLimitFilter(
            @Value("${app.http.max-request-body:100KB}") DataSize maxRequestBody,
            ObjectMapper objectMapper) {
        this.maxBytes = maxRequestBody.toBytes();
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isMultipart(request)) {
            chain.doFilter(request, response);
            return;
        }
        long declaredLength = request.getContentLengthLong();
        if (declaredLength > maxBytes) {
            SecurityResponseWriter.write(response, objectMapper, ErrorCode.PAYLOAD_TOO_LARGE);
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean isMultipart(HttpServletRequest request) {
        String contentType = request.getContentType();
        return contentType != null && contentType.toLowerCase().startsWith("multipart/");
    }
}
