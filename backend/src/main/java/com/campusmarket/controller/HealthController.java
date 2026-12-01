package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.HealthResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 健康检查：用于确认服务已启动，不依赖数据库与任何外部服务。
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @GetMapping("/health")
    public ApiResponse<HealthResponse> health() {
        return ApiResponse.ok(new HealthResponse("up", LocalDateTime.now(ZONE)));
    }
}
