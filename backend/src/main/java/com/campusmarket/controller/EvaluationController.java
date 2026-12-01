package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.ReviewCreateRequest;
import com.campusmarket.dto.ReviewResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.EvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 交接评价：申请人评价发布者（仅限已完成的认领单），以及公开查看某人收到的评价。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @PostMapping("/claims/{claimId}/reviews")
    @PreAuthorize("hasAuthority('evaluation:create')")
    public ApiResponse<ReviewResponse> create(@PathVariable Long claimId,
                                              @Valid @RequestBody ReviewCreateRequest request,
                                              @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(evaluationService.create(claimId, request, principal.id()));
    }

    /** 公开接口：任何人都能查看某位发布者收到的评价。 */
    @GetMapping("/users/{userId}/reviews")
    public ApiResponse<PageResponse<ReviewResponse>> listByReviewee(@PathVariable Long userId,
                                                                    @RequestParam(defaultValue = "1") int page,
                                                                    @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(evaluationService.listByReviewee(userId, page, pageSize));
    }
}
