package com.campusmarket.dto;

import java.util.List;

/**
 * 角色权限矩阵的一行：角色 + 该角色的全部权限点。
 *
 * <p>数据源是 {@code RoleAuthority}（鉴权的唯一事实来源），不是
 * {@code role_permission} 表——那张表是清单副本，用于运营核对与文档展示。</p>
 */
public record RolePermissionResponse(
        String role,
        String roleLabel,
        int count,
        List<String> permissions
) {
}
