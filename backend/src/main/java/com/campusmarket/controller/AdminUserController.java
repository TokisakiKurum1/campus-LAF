package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.RoleUpdateRequest;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理接口。
 *
 * <p>列表用只读的 {@code admin:list}（管理员与超管都可看），
 * 改角色用写入的 {@code admin:create}（仅超管）；读写权限点分开，
 * 避免哪天把列表开放给普通管理员时连带开放提权能力。</p>
 */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    /** 用户列表：支持按学号/昵称搜索，按创建时间倒序。 */
    @GetMapping
    @PreAuthorize("hasAuthority('admin:list')")
    public ApiResponse<PageResponse<UserResponse>> list(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int pageSize,
                                                        @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(adminUserService.list(page, pageSize, keyword));
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('admin:create')")
    public ApiResponse<UserResponse> updateRole(@PathVariable Long id,
                                                @Valid @RequestBody RoleUpdateRequest request,
                                                @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(adminUserService.updateRole(id, request.role(), principal.id()));
    }
}
