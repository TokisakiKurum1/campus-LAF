package com.campusmarket.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 为每个请求生成唯一 requestId，写入 SLF4J MDC 并通过响应头 {@code X-Request-Id} 返回。
 *
 * <p>requestId 一律由服务端生成，不采信客户端传入的同名头：否则日志可被外部构造，
 * 也无法保证与响应头一致。排障时把响应头里的值拿去搜日志即可串起整条链路。</p>
 *
 * <p>顺序设为最高优先级，保证请求体大小过滤、安全链、Controller 的日志都带得上它。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    /** 响应头名称，前端报错弹窗与日志检索都以它为准。 */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    /** MDC key，需与 logback-spring.xml 里的 {@code %X{requestId}} 保持一致。 */
    public static final String MDC_KEY = "requestId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString().replace("-", "");
        MDC.put(MDC_KEY, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // 线程池复用，必须清理，否则下一个请求会继承上一个的 requestId
            MDC.remove(MDC_KEY);
        }
    }
}
