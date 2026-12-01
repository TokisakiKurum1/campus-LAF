package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 修改用户角色的入参，只允许三个真实角色（GUEST 是授权矩阵里的伪角色，不能落到账号上）。
 */
public record RoleUpdateRequest(
        @NotBlank(message = "角色不能为空")
        @Pattern(regexp = "STUDENT|ADMIN|SUPER_ADMIN", message = "角色只能是 STUDENT、ADMIN 或 SUPER_ADMIN")
        String role
) {
}
