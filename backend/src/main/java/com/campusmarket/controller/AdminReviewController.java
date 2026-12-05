package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.BatchReviewRequest;
import com.campusmarket.dto.BatchReviewResponse;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.RejectRequest;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.ReviewService;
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
 * 管理端审核接口（待审队列 / 通过 / 驳回 / 违规下架）。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ReviewService reviewService;

    /** 待审队列：按提交时间升序，先提交先审。 */
    @GetMapping("/reviews")
    @PreAuthorize("hasAuthority('review:list')")
    public ApiResponse<PageResponse<ItemResponse>> pending(@RequestParam(defaultValue = "1") int page,
                                                           @RequestParam(defaultValue = "20") int pageSize,
                                                           @RequestParam(required = false) String type,
                                                           @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(reviewService.pending(page, pageSize, type, keyword));
    }

    @PostMapping("/reviews/{itemId}/approve")
    @PreAuthorize("hasAuthority('review:approve')")
    public ApiResponse<ItemResponse> approve(@PathVariable Long itemId,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(reviewService.approve(itemId, principal.id()));
    }

    /** 驳回：原因必填，缺失时由 @Valid 返回 40001。 */
    @PostMapping("/reviews/{itemId}/reject")
    @PreAuthorize("hasAuthority('review:reject')")
    public ApiResponse<ItemResponse> reject(@PathVariable Long itemId,
                                            @Valid @RequestBody RejectRequest request,
                                            @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(reviewService.reject(itemId, principal.id(), request.reason()));
    }

    /** 违规下架：已公开/认领中 → 已下架，原因必填。 */
    @PostMapping("/items/{id}/takedown")
    @PreAuthorize("hasAuthority('item:takedown')")
    public ApiResponse<ItemResponse> takedown(@PathVariable Long id,
                                              @Valid @RequestBody RejectRequest request,
                                              @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(reviewService.takedown(id, principal.id(), request.reason()));
    }

    /** 批量审核：一次最多 50 条；状态不允许的条目会被跳过并回传 ID。 */
    @PostMapping("/reviews/batch")
    @PreAuthorize("hasAuthority('review:batch')")
    public ApiResponse<BatchReviewResponse> batch(@Valid @RequestBody BatchReviewRequest request,
                                                  @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(reviewService.batch(
                request.itemIds(), request.action(), request.reason(), principal.id()));
    }
}
