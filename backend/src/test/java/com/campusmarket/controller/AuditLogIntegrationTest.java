package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.AuditLog;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AuditLogRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 审计日志查询（SA-02）接口测试。
 *
 * <p>覆盖：超管分页查询与操作人昵称、按动作/对象/时间范围筛选、
 * 普通管理员与学生与匿名一律拒绝、pageSize 上限压到 50。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuditLogIntegrationTest {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser superAdmin;
    private AppUser admin;
    private AppUser student;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        String hash = passwordEncoder.encode("Test@1234");
        superAdmin = appUserRepository.saveAndFlush(newUser("9300001", "超级管理员甲", "SUPER_ADMIN", hash));
        admin = appUserRepository.saveAndFlush(newUser("9300002", "管理员乙", "ADMIN", hash));
        student = appUserRepository.saveAndFlush(newUser("9300003", "学生丙", "STUDENT", hash));

        auditLogRepository.saveAndFlush(audit("ITEM_APPROVE", "ITEM", 101L, "信息合规", superAdmin.getId()));
        auditLogRepository.saveAndFlush(audit("ADMIN_ROLE_UPDATE", "USER", 202L, null, superAdmin.getId()));
        auditLogRepository.saveAndFlush(audit("ITEM_REJECT", "ITEM", 303L, "描述含联系方式", student.getId()));
    }

    @Test
    @DisplayName("1. 超管查询审计日志：分页字段与操作人昵称正确")
    void superAdminSeesAuditLogs() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.content[0].operatorNickname").value("学生丙"))
                .andExpect(jsonPath("$.data.content[0].action").value("ITEM_REJECT"));
    }

    @Test
    @DisplayName("2. 按动作筛选只返回匹配记录")
    void filterByAction() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("action", "ITEM_APPROVE")
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].targetId").value(101));
    }

    @Test
    @DisplayName("3. 按对象类型 + 对象 id 筛选")
    void filterByTarget() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("targetType", "ITEM")
                        .param("targetId", "303")
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].action").value("ITEM_REJECT"));
    }

    @Test
    @DisplayName("4. 时间范围按天包含：今天能查到、只查昨天查不到")
    void filterByDateRange() throws Exception {
        String today = LocalDate.now().format(DATE);
        String yesterday = LocalDate.now().minusDays(1).format(DATE);

        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("from", today)
                        .param("to", today)
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3));

        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("to", yesterday)
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    @DisplayName("5. 普通管理员没有 audit:read → 403 / 40301")
    void adminForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("6. 学生没有 audit:read → 403 / 40301")
    void studentForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("7. 匿名查询 → 401 / 40101")
    void anonymousRejected() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("8. pageSize 超过上限时压到 50")
    void pageSizeClamped() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("pageSize", "999")
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(50));
    }

    // ---------- 辅助方法 ----------

    private AuditLog audit(String action, String targetType, Long targetId, String reason, Long operatorId) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operatorId);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setReason(reason);
        return log;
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
