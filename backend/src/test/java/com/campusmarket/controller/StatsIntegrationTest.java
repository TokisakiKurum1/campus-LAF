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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 统计看板接口：只给有后台读权限的账号，且结构要稳定供 ECharts 直接消费。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StatsIntegrationTest {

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

    private AppUser admin;
    private AppUser superAdmin;
    private AppUser student;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        String hash = passwordEncoder.encode("Test@1234");
        admin = appUserRepository.saveAndFlush(newUser("9001101", "统计管理员", "ADMIN", hash));
        superAdmin = appUserRepository.saveAndFlush(newUser("9001102", "统计超管", "SUPER_ADMIN", hash));
        student = appUserRepository.saveAndFlush(newUser("9001103", "统计学生", "STUDENT", hash));
    }

    @Test
    @DisplayName("1. 管理员读看板 → 200，含四类聚合与近 7 天序列")
    void adminCanReadStats() throws Exception {
        mockMvc.perform(get("/api/admin/stats").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalItems").value(0))
                .andExpect(jsonPath("$.data.totalUsers").value(3))
                .andExpect(jsonPath("$.data.itemStatus.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.claimStatus.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.usersByRole.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.last7Days.length()").value(7));
    }

    @Test
    @DisplayName("2. 超级管理员也能读 → 200")
    void superAdminCanReadStats() throws Exception {
        mockMvc.perform(get("/api/admin/stats").header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("3. 学生读看板 → 403/40301")
    void studentForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/stats").header("Authorization", bearer(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("4. 匿名读看板 → 401/40101")
    void anonymousUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    private AppUser newUser(String studentNo, String nickname, String role, String hash) {
        AppUser user = new AppUser();
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        user.setPasswordHash(hash);
        user.setRole(role);
        user.setStatus("ACTIVE");
        user.setVerifiedAt(LocalDateTime.now());
        return user;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }
}
