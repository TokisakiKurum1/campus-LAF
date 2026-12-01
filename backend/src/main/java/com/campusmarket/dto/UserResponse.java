package com.campusmarket.dto;

import com.campusmarket.entity.AppUser;
import com.campusmarket.security.RoleAuthority;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 返回给前端的用户信息。
 *
 * <p>刻意不包含 {@code passwordHash}——实体永远不直接出 Service，
 * 所有对外字段都在这里显式列一遍。</p>
 */
public record UserResponse(
        Long id,
        String studentNo,
        String nickname,
        String role,
        String roleLabel,
        List<String> permissions,
        boolean verified,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt
) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getStudentNo(),
                user.getNickname(),
                user.getRole(),
                roleLabel(user.getRole()),
                RoleAuthority.permissionsOf(user.getRole()),
                user.getVerifiedAt() != null,
                user.getCreatedAt()
        );
    }

    public static String roleLabel(String role) {
        return switch (role == null ? "" : role) {
            case "STUDENT" -> "学生";
            case "ADMIN" -> "管理员";
            case "SUPER_ADMIN" -> "超级管理员";
            default -> role;
        };
    }
}
