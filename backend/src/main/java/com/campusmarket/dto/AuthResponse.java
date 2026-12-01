package com.campusmarket.dto;

/**
 * 登录成功的返回体：令牌 + 前端展示所需的用户信息。
 *
 * @param expiresIn 有效期（秒），前端据此决定何时提示重新登录
 */
public record AuthResponse(
        String token,
        String tokenType,
        long expiresIn,
        UserResponse user
) {

    public static AuthResponse of(String token, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(token, "Bearer", expiresInSeconds, user);
    }
}
