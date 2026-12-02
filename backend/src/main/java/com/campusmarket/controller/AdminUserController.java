package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.RoleUpdateRequest;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理接口，仅超级管理员可调用。
 *
 * <p>权限点用 {@code admin:create}（账号管理能力）而不是 {@code admin:list}：
 * 用"列表"权限去守卫"改角色"这种写操作，等到哪天把列表权限开放给普通管理员，
 * 就会连带把提权能力一起放出去。读写权限点必须分开。</p>
 */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('admin:create')")
    public ApiResponse<UserResponse> updateRole(@PathVariable Long id,
                                                @Valid @RequestBody RoleUpdateRequest request,
                                                @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(adminUserService.updateRole(id, request.role(), principal.id()));
    }
}
