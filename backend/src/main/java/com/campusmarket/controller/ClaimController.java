package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.ClaimResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.ClaimService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认领单接口。
 *
 * <p>接口级只校验"能不能看认领单"（`claim:read`），
 * "能不能看这一条"由 Service 比对 claimantId / publisherId 决定。</p>
 */
@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('claim:read')")
    public ApiResponse<ClaimResponse> detail(@PathVariable Long id,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.getById(id, principal.id()));
    }
}
