package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.AiCheckResponse;
import com.campusmarket.dto.AiInsightResponse;
import com.campusmarket.service.AiCheckService;
import com.campusmarket.service.AiInsightService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端的 AI 接口：审核预检与看板简报。
 *
 * <p>权限复用既有权限点：预检属于审核能力 {@code review:list}，
 * 简报属于看板能力 {@code review:list / admin:list}，不额外膨胀权限矩阵。</p>
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAiController {

    private final AiCheckService aiCheckService;
    private final AiInsightService aiInsightService;

    @GetMapping("/reviews/{itemId}/ai-check")
    @PreAuthorize("hasAuthority('review:list')")
    public ApiResponse<AiCheckResponse> check(@PathVariable Long itemId) {
        return ApiResponse.ok(aiCheckService.check(itemId));
    }

    @GetMapping("/stats/insight")
    @PreAuthorize("hasAnyAuthority('review:list','admin:list')")
    public ApiResponse<AiInsightResponse> insight() {
        return ApiResponse.ok(aiInsightService.insight());
    }
}
