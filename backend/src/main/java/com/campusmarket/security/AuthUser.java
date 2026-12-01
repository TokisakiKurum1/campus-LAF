package com.campusmarket.security;

import java.util.List;

/**
 * 已登录用户在请求上下文中的身份，作为 {@code Authentication#getPrincipal()} 使用。
 *
 * <p>只放展示与鉴权需要的最小集合，不含密码哈希；联系方式等敏感字段按需再查。</p>
 */
public record AuthUser(
        Long id,
        String studentNo,
        String nickname,
        String role,
        List<String> permissions
) {
}
