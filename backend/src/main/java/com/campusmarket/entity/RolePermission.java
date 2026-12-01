package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 角色授权：某角色拥有某个权限点。
 *
 * <p>矩阵与 docs/04-权限.md 第 2 节一致：
 * 游客 5、学生用户 27、管理员 13、超级管理员 16（管理员是超级管理员的子集）。
 * {@code GUEST} 是匿名访客的伪角色，只用于把"游客"一列物化，app_user.role 不取该值。</p>
 */
@Entity
@Table(name = "role_permission")
@Getter
@Setter
@NoArgsConstructor
public class RolePermission extends BaseEntity {

    @Column(name = "role", nullable = false, length = 20)
    private String role;

    @Column(name = "permission_id", nullable = false)
    private Long permissionId;
}
