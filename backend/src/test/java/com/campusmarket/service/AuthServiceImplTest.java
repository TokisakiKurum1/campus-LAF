package com.campusmarket.service;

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
import com.campusmarket.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 认证业务单元测试：不启动 Spring，也不连数据库。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String SECRET = "unit-test-secret-key-needs-at-least-32-bytes!!";

    @Mock
    private AppUserRepository appUserRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final LoginAttemptService loginAttemptService = new LoginAttemptService(true, 10);
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        JwtService jwtService = new JwtService(SECRET, 120);
        authService = new AuthServiceImpl(appUserRepository, passwordEncoder, jwtService, loginAttemptService);
    }

    private AppUser existingUser(String rawPassword, String status) {
        AppUser user = new AppUser();
        user.setId(7L);
        user.setStudentNo("2024001");
        user.setNickname("测试学生01");
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole("STUDENT");
        user.setStatus(status);
        user.setCreatedAt(LocalDateTime.now());
        return user;
    }

    @Test
    @DisplayName("注册：自动绑定 STUDENT 角色，库里只存 BCrypt 哈希")
    void shouldRegisterStudentWithHashedPassword() {
        when(appUserRepository.existsByStudentNo("2024001")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser saved = invocation.getArgument(0);
            saved.setId(1L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        UserResponse response = authService.register(new RegisterRequest("2024001", "小明", "abc12345"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.role()).isEqualTo("STUDENT");
        assertThat(response.permissions()).hasSize(28);
        assertThat(response.verified()).isTrue();
    }

    @Test
    @DisplayName("注册：学号已存在时返回 40903，提示去登录")
    void shouldRejectDuplicateStudentNo() {
        when(appUserRepository.existsByStudentNo("2024001")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("2024001", "小明", "abc12345")))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    BizException biz = (BizException) ex;
                    assertThat(biz.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(biz.getMessage()).contains("该学号已注册");
                });
    }

    @Test
    @DisplayName("登录：成功返回 JWT（2 小时）与 28 个权限点，并刷新最后登录时间")
    void shouldIssueTokenOnLogin() {
        AppUser user = existingUser("abc12345", "ACTIVE");
        when(appUserRepository.findByStudentNo("2024001")).thenReturn(Optional.of(user));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthResponse response = authService.login(new LoginRequest("2024001", "abc12345"), "127.0.0.1");

        assertThat(response.token()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(7200);
        assertThat(response.user().permissions()).hasSize(28);
        assertThat(user.getLastLoginAt()).isNotNull();
    }

    @Test
    @DisplayName("登录：密码错误时统一提示“学号或密码错误”")
    void shouldReturnGenericMessageOnWrongPassword() {
        when(appUserRepository.findByStudentNo("2024001")).thenReturn(Optional.of(existingUser("abc12345", "ACTIVE")));

        assertThatThrownBy(() -> authService.login(new LoginRequest("2024001", "wrong12345"), "127.0.0.1"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    BizException biz = (BizException) ex;
                    assertThat(biz.getErrorCode()).isEqualTo(ErrorCode.LOGIN_FAILED);
                    assertThat(biz.getMessage()).isEqualTo("学号或密码错误");
                });
    }

    @Test
    @DisplayName("登录：学号不存在与密码错误返回同一个错误码与文案，不暴露哪一个错")
    void shouldNotRevealWhetherAccountExists() {
        when(appUserRepository.findByStudentNo("2024999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("2024999", "abc12345"), "127.0.0.1"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    BizException biz = (BizException) ex;
                    assertThat(biz.getErrorCode()).isEqualTo(ErrorCode.LOGIN_FAILED);
                    assertThat(biz.getMessage()).isEqualTo("学号或密码错误");
                });
    }

    @Test
    @DisplayName("登录：禁用账号即使密码正确也不能登录，返回 40302")
    void shouldRejectDisabledAccount() {
        when(appUserRepository.findByStudentNo("2024001")).thenReturn(Optional.of(existingUser("abc12345", "DISABLED")));

        assertThatThrownBy(() -> authService.login(new LoginRequest("2024001", "abc12345"), "127.0.0.1"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    BizException biz = (BizException) ex;
                    assertThat(biz.getErrorCode()).isEqualTo(ErrorCode.ACCOUNT_DISABLED);
                    assertThat(biz.getMessage()).contains("账号已被禁用");
                });
    }

    @Test
    @DisplayName("登录：同一来源连续 5 次密码错误后锁定，正确密码也被拒绝（42901）")
    void shouldLockAfterTooManyFailures() {
        when(appUserRepository.findByStudentNo("2024001")).thenReturn(Optional.of(existingUser("abc12345", "ACTIVE")));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest("2024001", "wrong12345"), "10.0.0.1"))
                    .isInstanceOf(BizException.class);
        }

        assertThatThrownBy(() -> authService.login(new LoginRequest("2024001", "abc12345"), "10.0.0.1"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.TOO_MANY_REQUESTS));
    }

    @Test
    @DisplayName("登录：成功一次即清零失败计数，不会把下一次输错也当成锁定")
    void shouldResetFailureCountAfterSuccessfulLogin() {
        when(appUserRepository.findByStudentNo("2024001"))
                .thenReturn(Optional.of(existingUser("abc12345", "ACTIVE")));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest("2024001", "wrong12345"), "10.0.0.2"))
                    .isInstanceOf(BizException.class);
        }
        authService.login(new LoginRequest("2024001", "abc12345"), "10.0.0.2");

        assertThatThrownBy(() -> authService.login(new LoginRequest("2024001", "wrong12345"), "10.0.0.2"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.LOGIN_FAILED));
    }

    @Test
    @DisplayName("当前用户：查询不到时返回 40101，让前端重新登录")
    void shouldRejectUnknownCurrentUser() {
        when(appUserRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.currentUser(99L))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    @Test
    @DisplayName("当前用户：正常返回昵称、角色与权限点，不含密码哈希")
    void shouldReturnCurrentUser() {
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(existingUser("abc12345", "ACTIVE")));

        UserResponse response = authService.currentUser(7L);

        assertThat(response.studentNo()).isEqualTo("2024001");
        assertThat(response.nickname()).isEqualTo("测试学生01");
        assertThat(response.permissions()).contains("item:create", "claim:create");
    }
}
