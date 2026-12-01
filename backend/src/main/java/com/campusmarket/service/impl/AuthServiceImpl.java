package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.AuthResponse;
import com.campusmarket.dto.LoginRequest;
import com.campusmarket.dto.RegisterRequest;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.entity.AppUser;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.security.JwtService;
import com.campusmarket.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 认证实现。
 *
 * <p>两个刻意的设计：</p>
 * <ol>
 *   <li>用户不存在与密码错误返回<b>完全相同</b>的错误码与文案，且都对一个假哈希跑一次
 *       BCrypt 校验，避免通过响应时间或文案枚举出"哪些学号已注册"。</li>
 *   <li>禁用账号在密码校验<b>之前</b>就被拦截，且提示与凭据错误区分开——
 *       要求 5 的语义是"禁用了就不能登录"，用户需要知道去找谁解封。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** 用于抹平"用户不存在"与"密码错误"耗时差异的假哈希（明文无意义）。 */
    private static final String DUMMY_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String ROLE_STUDENT = "STUDENT";

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (appUserRepository.existsByStudentNo(request.studentNo())) {
            throw new BizException(ErrorCode.DUPLICATE, "该学号已注册，请直接登录");
        }

        AppUser user = new AppUser();
        user.setStudentNo(request.studentNo());
        user.setNickname(request.nickname());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(ROLE_STUDENT);
        user.setStatus(STATUS_ACTIVE);
        // 本地密码注册视为已完成本校身份绑定；接入学校统一认证后改由认证回调写入该时间
        user.setVerifiedAt(LocalDateTime.now());

        AppUser saved = appUserRepository.save(user);
        log.info("[Auth] 新用户注册成功：studentNo={}，role={}", saved.getStudentNo(), saved.getRole());
        return UserResponse.from(saved);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        AppUser user = appUserRepository.findByStudentNo(request.studentNo()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), DUMMY_HASH);
            throw new BizException(ErrorCode.LOGIN_FAILED, "学号或密码错误");
        }
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED, "账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.LOGIN_FAILED, "学号或密码错误");
        }

        user.setLastLoginAt(LocalDateTime.now());
        appUserRepository.save(user);

        JwtService.IssuedToken issued = jwtService.issue(user);
        log.info("[Auth] 登录成功：studentNo={}，role={}", user.getStudentNo(), user.getRole());
        return AuthResponse.of(issued.token(), issued.expiresInSeconds(), UserResponse.from(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse currentUser(Long userId) {
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录"));
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED, "账号已被禁用，请联系管理员");
        }
        return UserResponse.from(user);
    }
}
