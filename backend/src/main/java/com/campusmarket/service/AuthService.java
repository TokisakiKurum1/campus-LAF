package com.campusmarket.service;

import com.campusmarket.dto.AuthResponse;
import com.campusmarket.dto.LoginRequest;
import com.campusmarket.dto.RegisterRequest;
import com.campusmarket.dto.UserResponse;

/**
 * 认证相关业务。
 *
 * <p>Controller 只做参数绑定与响应包装，所有校验顺序、错误文案、令牌签发都在实现类里。</p>
 */
public interface AuthService {

    /** 注册：学号唯一，自动绑定 STUDENT 角色。 */
    UserResponse register(RegisterRequest request);

    /**
     * 登录：成功返回 JWT 与用户信息；失败统一提示"学号或密码错误"。
     *
     * @param clientIp 调用方 IP，与学号一起作为"登录失败计数"的维度，
     *                 避免他人恶意输错密码把账号锁死
     */
    AuthResponse login(LoginRequest request, String clientIp);

    /** 当前登录人信息。 */
    UserResponse currentUser(Long userId);

    /**
     * 登出：JWT 无状态，服务端不维护会话，这里只做审计日志；
     * 令牌在客户端丢弃，剩余有效期内仍可用（已知取舍，见安全审查记录）。
     */
    void logout(Long userId);
}
