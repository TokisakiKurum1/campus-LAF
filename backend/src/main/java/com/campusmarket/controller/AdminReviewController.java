package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端审核接口。
 */
@RestController
@RequestMapping("/api/admin/items")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ReviewService reviewService;

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('review:approve')")
    public ApiResponse<ItemResponse> approve(@PathVariable Long id) {
        return ApiResponse.ok(reviewService.approve(id));
    }
}
