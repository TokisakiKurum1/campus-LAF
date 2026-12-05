package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.AuthResponse;
import com.campusmarket.dto.LoginRequest;
import com.campusmarket.dto.RegisterRequest;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册、登录、当前用户。
 *
 * <p>Controller 只做参数绑定与响应包装，不写业务分支、不碰实体。</p>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ApiResponse<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    /**
     * 登录。把来源 IP 一并交给 Service，与学号组成"失败计数"维度：
     * 只按学号锁会让攻击者用 5 次错密码把任意同学锁在门外。
     *
     * <p>这里取 {@code getRemoteAddr()} 而不是 {@code X-Forwarded-For}：
     * 当前没有可信反向代理，请求头可被伪造，直接采信等于让限流形同虚设。
     * 将来部署到 Nginx 之后，应改为读取代理写入的固定头并只信任该代理解析的地址。</p>
     */
    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.ok(authService.login(request, httpRequest.getRemoteAddr()));
    }

    @GetMapping("/me")
    @PreAuthorize("hasAuthority('auth:me')")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(authService.currentUser(principal.id()));
    }

    /**
     * 登出：无状态 JWT，服务端只记审计日志；客户端负责丢弃令牌。
     */
    @PostMapping("/logout")
    @PreAuthorize("hasAuthority('auth:logout')")
    public ApiResponse<Void> logout(@AuthenticationPrincipal AuthUser principal) {
        authService.logout(principal.id());
        return ApiResponse.ok();
    }
}
