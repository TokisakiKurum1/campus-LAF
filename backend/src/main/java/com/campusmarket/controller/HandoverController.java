package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.HandoverRequest;
import com.campusmarket.dto.HandoverResponse;
import com.campusmarket.dto.HandoverRevisionResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.HandoverService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 交接表单接口（S-08 / I-02）。
 *
 * <p>权限点只用 {@code handover:*}（仅学生持有）：管理员不参与交接，
 * 也不能替双方约定时间地点。数据归属（是否为认领单双方）由 Service 判断。</p>
 */
@RestController
@RequestMapping("/api/claims/{claimId}/handover")
@RequiredArgsConstructor
public class HandoverController {

    private final HandoverService handoverService;

    @GetMapping
    @PreAuthorize("hasAuthority('handover:read')")
    public ApiResponse<HandoverResponse> get(@PathVariable Long claimId,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(handoverService.get(claimId, principal.id()));
    }

    @PutMapping
    @PreAuthorize("hasAuthority('handover:write')")
    public ApiResponse<HandoverResponse> save(@PathVariable Long claimId,
                                              @Valid @RequestBody HandoverRequest request,
                                              @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(handoverService.save(claimId, request, principal.id()));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAuthority('handover:read-history')")
    public ApiResponse<List<HandoverRevisionResponse>> history(@PathVariable Long claimId,
                                                               @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(handoverService.history(claimId, principal.id()));
    }
}
