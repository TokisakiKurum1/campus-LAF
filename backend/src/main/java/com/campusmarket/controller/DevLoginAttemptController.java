package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.security.LoginAttemptService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 调试接口：清空登录失败计数。
 *
 * <p>只在 test/dev profile 且 {@code app.security.login-lock.debug-reset=true} 时存在，
 * 生产环境两条都命中不了，因此不会暴露"清零锁定"的口子。</p>
 */
@RestController
@RequestMapping("/api/dev")
@Profile({"dev", "test"})
@ConditionalOnProperty(prefix = "app.security.login-lock", name = "debug-reset", havingValue = "true")
public class DevLoginAttemptController {

    private final LoginAttemptService loginAttemptService;

    public DevLoginAttemptController(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @PostMapping("/login-attempts/reset")
    public ApiResponse<Map<String, Object>> reset(@RequestParam(required = false) Boolean showWindow) {
        loginAttemptService.resetAll();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reset", true);
        data.put("lockMinutes", loginAttemptService.lockMinutes());
        data.put("enabled", loginAttemptService.isEnabled());
        return ApiResponse.ok(data);
    }
}
