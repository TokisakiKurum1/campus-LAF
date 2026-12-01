package com.campusmarket.security;

import com.campusmarket.common.ErrorCode;
import com.campusmarket.entity.AppUser;
import com.campusmarket.repository.AppUserRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * 解析 {@code Authorization: Bearer <token>}，把用户身份放进 SecurityContext。
 *
 * <p>每次请求按令牌里的用户 id 回查一次数据库，为的是让"禁用/删除"立即生效——
 * 否则一个被禁用的账号还能拿着未过期的旧令牌继续用两小时。</p>
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AppUserRepository appUserRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

        Long userId;
        try {
            userId = jwtService.parseUserId(token);
        } catch (ExpiredJwtException ex) {
            reject(response, ErrorCode.TOKEN_EXPIRED);
            return;
        } catch (JwtException | IllegalArgumentException ex) {
            reject(response, ErrorCode.TOKEN_INVALID);
            return;
        }

        Optional<AppUser> found = appUserRepository.findById(userId);
        if (found.isEmpty()) {
            reject(response, ErrorCode.TOKEN_INVALID);
            return;
        }
        AppUser user = found.get();
        if (!"ACTIVE".equals(user.getStatus())) {
            reject(response, ErrorCode.ACCOUNT_DISABLED);
            return;
        }

        List<String> permissions = RoleAuthority.permissionsOf(user.getRole());
        AuthUser principal = new AuthUser(user.getId(), user.getStudentNo(), user.getNickname(), user.getRole(), permissions);
        List<SimpleGrantedAuthority> authorities = RoleAuthority.authoritiesOf(user.getRole()).stream()
                .map(SimpleGrantedAuthority::new)
                .toList();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    private void reject(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        SecurityResponseWriter.write(response, objectMapper, errorCode);
    }
}
