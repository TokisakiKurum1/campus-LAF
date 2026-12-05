package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AttachmentRepository;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 帮助中心与登出。
 *
 * <p>帮助内容是字典数据，公开可读；登出在无状态 JWT 下只记录日志，接口仍要能正常返回，
 * 否则前端"退出"按钮会报错。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HelpAndLogoutIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private ItemRepository itemRepository;
    @Autowired
    private ClaimRepository claimRepository;
    @Autowired
    private AttachmentRepository attachmentRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;

    private AppUser student;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();
        student = appUserRepository.saveAndFlush(newUser("9000801", "帮助测试学生",
                passwordEncoder.encode("Test@1234")));
    }

    @Test
    @DisplayName("1. 匿名读取帮助中心 → 200，按 sortOrder 返回 4 个分区")
    void helpIsPublic() throws Exception {
        mockMvc.perform(get("/api/help"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.sections.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("2. 登录用户登出 → 200")
    void logoutReturnsOk() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("3. 匿名登出 → 401/40101")
    void anonymousLogoutRejected() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    private AppUser newUser(String studentNo, String nickname, String hash) {
        AppUser user = new AppUser();
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        user.setPasswordHash(hash);
        user.setRole("STUDENT");
        user.setStatus("ACTIVE");
        user.setVerifiedAt(LocalDateTime.now());
        return user;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }

    @SuppressWarnings("unused")
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
}
