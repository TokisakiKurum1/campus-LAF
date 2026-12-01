package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.CancelRequest;
import com.campusmarket.dto.ClaimCreateRequest;
import com.campusmarket.dto.ClaimResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.RejectRequest;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.ClaimService;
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
 * 认领单接口（模板里的"订单"）。
 *
 * <p>权限分两层：{@code @PreAuthorize} 拦"这个角色能不能做这类事"，
 * 具体"是不是这条信息的发布者 / 这条申请是不是你的"由 Service 判（越权 10007）。</p>
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;

    /** 发起认领意向。 */
    @PostMapping("/items/{itemId}/claims")
    @PreAuthorize("hasAuthority('claim:create')")
    public ApiResponse<ClaimResponse> create(@PathVariable Long itemId,
                                             @Valid @RequestBody ClaimCreateRequest request,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.create(itemId, request, principal.id()));
    }

    /** 我发布的信息收到了哪些认领申请。 */
    @GetMapping("/items/{itemId}/claims")
    @PreAuthorize("hasAuthority('claim:list-received')")
    public ApiResponse<PageResponse<ClaimResponse>> received(@PathVariable Long itemId,
                                                             @RequestParam(defaultValue = "1") int page,
                                                             @RequestParam(defaultValue = "20") int pageSize,
                                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.received(itemId, page, pageSize, principal.id()));
    }

    /** 我的认领单：role=buyer 我申请的，role=seller 我收到的。 */
    @GetMapping("/claims/mine")
    @PreAuthorize("hasAuthority('claim:list-mine')")
    public ApiResponse<PageResponse<ClaimResponse>> mine(@RequestParam(defaultValue = "buyer") String role,
                                                         @RequestParam(defaultValue = "1") int page,
                                                         @RequestParam(defaultValue = "20") int pageSize,
                                                         @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.mine(role, page, pageSize, principal.id()));
    }

    /** 认领单详情：只有认领人、发布者、管理员能看。 */
    @GetMapping("/claims/{id}")
    @PreAuthorize("hasAuthority('claim:read')")
    public ApiResponse<ClaimResponse> detail(@PathVariable Long id,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.detail(id, principal.id(), principal.role()));
    }

    /** 发布者确认认领。 */
    @PostMapping("/claims/{id}/accept")
    @PreAuthorize("hasAuthority('claim:accept')")
    public ApiResponse<ClaimResponse> accept(@PathVariable Long id,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.accept(id, principal.id()));
    }

    /** 发布者拒绝认领。 */
    @PostMapping("/claims/{id}/reject")
    @PreAuthorize("hasAuthority('claim:reject')")
    public ApiResponse<ClaimResponse> reject(@PathVariable Long id,
                                             @Valid @RequestBody RejectRequest request,
                                             @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.reject(id, request.reason(), principal.id()));
    }

    /** 申请人撤回。 */
    @PostMapping("/claims/{id}/withdraw")
    @PreAuthorize("hasAuthority('claim:withdraw')")
    public ApiResponse<ClaimResponse> withdraw(@PathVariable Long id,
                                               @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.withdraw(id, principal.id()));
    }

    /** 取消交接（双方都可发起）。 */
    @PostMapping("/claims/{id}/cancel")
    @PreAuthorize("hasAuthority('claim:cancel')")
    public ApiResponse<ClaimResponse> cancel(@PathVariable Long id,
                                             @Valid @RequestBody(required = false) CancelRequest request,
                                             @AuthenticationPrincipal AuthUser principal) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.ok(claimService.cancel(id, reason, principal.id()));
    }

    /** 确认交接：双方各确认一次。 */
    @PostMapping("/claims/{id}/confirm")
    @PreAuthorize("hasAuthority('claim:confirm')")
    public ApiResponse<ClaimResponse> confirm(@PathVariable Long id,
                                              @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(claimService.confirm(id, principal.id()));
    }
}
