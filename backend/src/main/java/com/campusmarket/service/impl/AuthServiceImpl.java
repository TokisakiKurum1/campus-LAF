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
import com.campusmarket.security.LoginAttemptService;
import com.campusmarket.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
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
    private final LoginAttemptService loginAttemptService;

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

        AppUser saved;
        try {
            saved = appUserRepository.save(user);
        } catch (DataIntegrityViolationException ex) {
            // 并发注册同一学号时，唯一索引兜底；对外仍是同一个 40903，不暴露内部异常
            log.warn("[Auth] 注册撞唯一索引：studentNo={}", maskStudentNo(request.studentNo()));
            throw new BizException(ErrorCode.DUPLICATE, "该学号已注册，请直接登录");
        }
        log.info("[Auth] 新用户注册成功：studentNo={}，role={}", maskStudentNo(saved.getStudentNo()), saved.getRole());
        return UserResponse.from(saved);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, String clientIp) {
        // 先看是否已被锁定：锁定期间连库都不查，避免拿撞库请求消耗数据库与 BCrypt
        loginAttemptService.ensureNotLocked(request.studentNo(), clientIp);

        AppUser user = appUserRepository.findByStudentNo(request.studentNo()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), DUMMY_HASH);
            int remaining = loginAttemptService.onFailure(request.studentNo(), clientIp);
            log.warn("[Auth] 登录失败：studentNo={}，原因=学号不存在，剩余尝试次数={}",
                    maskStudentNo(request.studentNo()), remaining);
            throw loginFailure(remaining);
        }
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            log.warn("[Auth] 登录失败：studentNo={}，原因=账号已禁用", maskStudentNo(user.getStudentNo()));
            throw new BizException(ErrorCode.ACCOUNT_DISABLED, "账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int remaining = loginAttemptService.onFailure(request.studentNo(), clientIp);
            log.warn("[Auth] 登录失败：studentNo={}，原因=密码错误，剩余尝试次数={}",
                    maskStudentNo(user.getStudentNo()), remaining);
            throw loginFailure(remaining);
        }

        loginAttemptService.onSuccess(request.studentNo(), clientIp);
        user.setLastLoginAt(LocalDateTime.now());
        appUserRepository.save(user);

        JwtService.IssuedToken issued = jwtService.issue(user);
        log.info("[Auth] 登录成功：studentNo={}，role={}，来源IP={}",
                maskStudentNo(user.getStudentNo()), user.getRole(), clientIp);
        return AuthResponse.of(issued.token(), issued.expiresInSeconds(), UserResponse.from(user));
    }

    /**
     * 凭据错误统一口径：未达上限一律 40104（不区分学号是否存在、密码是否错误），
     * 达到上限的那一次改为 42901，并带上配置的锁定时长。
     */
    private BizException loginFailure(int remaining) {
        if (remaining > 0) {
            return new BizException(ErrorCode.LOGIN_FAILED, "学号或密码错误");
        }
        return new BizException(ErrorCode.TOO_MANY_REQUESTS,
                "登录失败次数过多，请 " + loginAttemptService.lockMinutes() + " 分钟后再试");
    }

    /** 日志里只留部分学号，避免整份学号清单落进日志文件。 */
    private static String maskStudentNo(String studentNo) {
        if (studentNo == null || studentNo.length() <= 5) {
            return "****";
        }
        return studentNo.substring(0, 3) + "****" + studentNo.substring(studentNo.length() - 2);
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

    @Override
    public void logout(Long userId) {
        // 无状态 JWT：服务端没有会话可清，只留一条审计日志供"谁在什么时候退出"追溯
        log.info("[Auth] 登出：userId={}", userId);
    }
}
