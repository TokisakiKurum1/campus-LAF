package com.campusmarket.security;

import java.util.List;
import java.util.Map;

/**
 * 角色到权限点的静态映射，是鉴权的唯一事实来源。
 *
 * <p>与 docs/04-权限.md 第 1、2 节一一对应；{@code permission} / {@code role_permission}
 * 两张表只是这份清单落库后的副本，用于后台展示与运营核对。鉴权时不查库——
 * 零 IO，权限点写错编译即失败，测试也不需要准备数据库。</p>
 *
 * <p>若未来出现"按人授权、运营在线改权限即时生效"的需求，只需在登录时把
 * role_permission 拼进 GrantedAuthority，接口上的 {@code @PreAuthorize} 一行都不用动。</p>
 */
public final class RoleAuthority {

    /** 角色前缀，Spring Security 约定：hasRole('ADMIN') 等价于 hasAuthority('ROLE_ADMIN')。 */
    public static final String ROLE_PREFIX = "ROLE_";

    /** 游客（匿名访客）可用的权限点。GUEST 只存在于授权矩阵，不会写入 app_user.role。 */
    public static final List<String> GUEST = List.of(
            "auth:login",
            "item:read-public",
            "item:read-detail",
            "dict:read",
            "help:read"
    );

    /** 学生 28 个：游客的 5 个 + 交易与本人操作类 23 个。 */
    public static final List<String> STUDENT = List.of(
            "auth:login", "auth:logout", "auth:me",
            "item:read-public", "item:read-detail", "dict:read", "help:read",
            "item:create", "item:read-own", "item:update-own", "item:close-own",
            "item:resubmit-own", "item:duplicate-own", "item:renew-own",
            "upload:image",
            "claim:create", "claim:list-received", "claim:list-mine", "claim:read",
            "claim:accept", "claim:reject", "claim:withdraw", "claim:cancel", "claim:confirm",
            "handover:write", "handover:read", "handover:read-history",
            "evaluation:create"
    );

    /** 管理员 14 个：审核与处置能力 + 认领单只读（处理冒领纠纷时查看，不参与交易）。 */
    public static final List<String> ADMIN = List.of(
            "auth:login", "auth:logout", "auth:me",
            "item:read-public", "item:read-detail", "dict:read", "help:read",
            "review:list", "review:approve", "review:reject", "review:batch",
            "item:takedown", "item:read-full",
            "claim:read"
    );

    /** 超级管理员 17 个：管理员 14 个 + 账号管理与审计 3 个（超集关系）。 */
    public static final List<String> SUPER_ADMIN = List.of(
            "auth:login", "auth:logout", "auth:me",
            "item:read-public", "item:read-detail", "dict:read", "help:read",
            "review:list", "review:approve", "review:reject", "review:batch",
            "item:takedown", "item:read-full",
            "claim:read",
            "admin:create", "admin:list", "audit:read"
    );

    private static final Map<String, List<String>> BY_ROLE = Map.of(
            "GUEST", GUEST,
            "STUDENT", STUDENT,
            "ADMIN", ADMIN,
            "SUPER_ADMIN", SUPER_ADMIN
    );

    private RoleAuthority() {
    }

    /**
     * 取某个角色的权限点清单；未知角色返回空列表（宁可少授权，不能多授权）。
     */
    public static List<String> permissionsOf(String role) {
        if (role == null) {
            return List.of();
        }
        return BY_ROLE.getOrDefault(role, List.of());
    }

    /**
     * 组装成 Spring Security 的 authority 列表：角色本身 + 每个权限点。
     */
    public static List<String> authoritiesOf(String role) {
        return java.util.stream.Stream.concat(
                        java.util.stream.Stream.of(ROLE_PREFIX + role),
                        permissionsOf(role).stream())
                .toList();
    }
}
