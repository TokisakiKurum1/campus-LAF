package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.AuditLog;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ClaimReviewRepository;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 角色变更接口的安全测试（真库 + 完整过滤器链）。
 *
 * <p>重点不是"能不能改"，而是三件事：</p>
 * <ol>
 *   <li>只有超级管理员能改（普通管理员有审核权，但不能碰账号角色）；</li>
 *   <li>任何人不能改自己的角色，避免把自己降级或自升；</li>
 *   <li>每次改角色都写审计日志，"谁把谁升成管理员"必须可追溯。</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminRoleUpdateIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ClaimReviewRepository claimReviewRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser superAdmin;
    private AppUser admin;
    private AppUser target;

    @BeforeEach
    void setUp() {
        claimReviewRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        String hash = passwordEncoder.encode("Test@1234");
        superAdmin = appUserRepository.saveAndFlush(newUser("9200001", "超管甲", "SUPER_ADMIN", hash));
        admin = appUserRepository.saveAndFlush(newUser("9200002", "管理员甲", "ADMIN", hash));
        target = appUserRepository.saveAndFlush(newUser("9200003", "学生甲", "STUDENT", hash));
    }

    @Test
    @DisplayName("超级管理员改角色：200，库里角色生效，并留下 ADMIN_ROLE_UPDATE 审计")
    void superAdminCanUpdateRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/" + target.getId() + "/roles")
                        .header("Authorization", bearer(superAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        AppUser reloaded = appUserRepository.findById(target.getId()).orElseThrow();
        assertThat(reloaded.getRole()).isEqualTo("ADMIN");

        List<AuditLog> logs = auditLogRepository.findAll();
        assertThat(logs).hasSize(1);
        AuditLog log = logs.get(0);
        assertThat(log.getAction()).isEqualTo("ADMIN_ROLE_UPDATE");
        assertThat(log.getTargetType()).isEqualTo("USER");
        assertThat(log.getTargetId()).isEqualTo(target.getId());
        assertThat(log.getOperatorId()).isEqualTo(superAdmin.getId());
        assertThat(log.getDetailJson()).contains("STUDENT").contains("ADMIN");
    }

    @Test
    @DisplayName("普通管理员改角色：403 + 40301（没有 admin:create）")
    void normalAdminCannotUpdateRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/" + target.getId() + "/roles")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        assertThat(appUserRepository.findById(target.getId()).orElseThrow().getRole()).isEqualTo("STUDENT");
        assertThat(auditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("超级管理员改自己的角色：400 + 40001，避免自降权限把系统锁死")
    void superAdminCannotUpdateOwnRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/" + superAdmin.getId() + "/roles")
                        .header("Authorization", bearer(superAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"STUDENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        assertThat(appUserRepository.findById(superAdmin.getId()).orElseThrow().getRole())
                .isEqualTo("SUPER_ADMIN");
    }

    @Test
    @DisplayName("未登录改角色：401 + 40101")
    void anonymousCannotUpdateRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/" + target.getId() + "/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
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
}
