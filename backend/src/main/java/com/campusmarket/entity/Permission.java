package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 权限点定义。
 *
 * <p>代码与 docs/04-权限.md 第 1 节完全一致，格式为 {@code 模块:动作}，
 * 例如 {@code item:create}。角色与权限点的关系见 {@link RolePermission}。</p>
 *
 * <p>注意：本文档只是"权限清单的持久化副本"，运行时判定仍以代码里的
 * {@code @PreAuthorize("hasAuthority('item:create')")} 为准；改权限点必须先改文档。</p>
 */
@Entity
@Table(name = "permission")
@Getter
@Setter
@NoArgsConstructor
public class Permission extends BaseEntity {

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "module", nullable = false, length = 32)
    private String module;

    @Column(name = "action", nullable = false, length = 48)
    private String action;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;
}
