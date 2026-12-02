package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.RolePermissionResponse;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.security.RoleAuthority;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限矩阵只读接口（后台"权限配置"页展示用）。
 *
 * <p>只读是刻意的：本项目的鉴权用代码常量 + {@code @PreAuthorize}，
 * 权限点写错编译期就失败，运行时也不查库。运营在这里看到的是
 * {@code RoleAuthority} 的实时映射，而不是一张可随意编辑的表——
 * 真要支持"在线改权限"，需要先改鉴权方案（登录时把 role_permission 拼进
 * GrantedAuthority），那是另一个设计决策，不在只读页里偷偷做。</p>
 */
@RestController
@RequestMapping("/api/admin/permissions")
public class PermissionController {

    private static final List<String> ROLES = List.of("GUEST", "STUDENT", "ADMIN", "SUPER_ADMIN");

    /** 四个角色的权限点清单，按固定顺序返回，前端直接渲染成矩阵。 */
    @GetMapping
    @PreAuthorize("hasAuthority('admin:list')")
    public ApiResponse<List<RolePermissionResponse>> matrix() {
        List<RolePermissionResponse> rows = ROLES.stream()
                .map(role -> {
                    List<String> permissions = RoleAuthority.permissionsOf(role);
                    return new RolePermissionResponse(
                            role,
                            roleLabel(role),
                            permissions.size(),
                            permissions
                    );
                })
                .toList();
        return ApiResponse.ok(rows);
    }

    private static String roleLabel(String role) {
        // GUEST 不是真实账号角色，单独给个中文名；其余复用用户 DTO 的映射
        return "GUEST".equals(role) ? "游客（未登录）" : UserResponse.roleLabel(role);
    }
}
