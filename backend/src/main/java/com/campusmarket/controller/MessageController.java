package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.MessageResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内消息接口。
 *
 * <p>消息是"人"的数据，不按角色区分能力：只要登录，就只能读写发给自己的消息，
 * 归属校验放在 Service（按 recipientId 过滤），因此用 isAuthenticated 而不是权限点。</p>
 */
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResponse<MessageResponse>> list(@RequestParam(defaultValue = "1") int page,
                                                           @RequestParam(defaultValue = "20") int pageSize,
                                                           @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(messageService.list(principal.id(), page, pageSize));
    }

    @GetMapping("/unread-count")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Long> unreadCount(@AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(messageService.unreadCount(principal.id()));
    }

    @PostMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<MessageResponse> markRead(@PathVariable Long id,
                                                 @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(messageService.markRead(id, principal.id()));
    }

    @PostMapping("/read-all")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Integer> markAllRead(@AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(messageService.markAllRead(principal.id()));
    }
}
