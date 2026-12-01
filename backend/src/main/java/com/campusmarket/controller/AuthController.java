package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.AuthResponse;
import com.campusmarket.dto.LoginRequest;
import com.campusmarket.dto.RegisterRequest;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.AuthService;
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

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @GetMapping("/me")
    @PreAuthorize("hasAuthority('auth:me')")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(authService.currentUser(principal.id()));
    }
}
