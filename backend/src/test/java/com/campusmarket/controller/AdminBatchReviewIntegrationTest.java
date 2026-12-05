package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AttachmentRepository;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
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
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 批量审核：一次最多 50 条，逐条走单条审核的状态机与审计逻辑。
 *
 * <p>连真库的原因：批量结果里的 processed / skipped 取决于每条的实时状态，
 * 且驳回原因、审计行都要落库核对。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminBatchReviewIntegrationTest {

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
    private CategoryRepository categoryRepository;
    @Autowired
    private LocationRepository locationRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;

    private AppUser publisher;
    private AppUser admin;
    private AppUser student;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD").orElseThrow();
        Location location = locationRepository.findByCode("LIBRARY_1F").orElseThrow();
        categoryId = category.getId();
        locationId = location.getId();

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9001001", "批量发布者", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9001002", "批量管理员", "ADMIN", hash));
        student = appUserRepository.saveAndFlush(newUser("9001003", "批量学生", "STUDENT", hash));
    }

    @Test
    @DisplayName("1. 批量通过 2 条 → processed=2，两条都变成已公开")
    void batchApprove() throws Exception {
        Long a = create("批量通过 A");
        Long b = create("批量通过 B");

        mockMvc.perform(post("/api/admin/reviews/batch")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(a, b), "APPROVE", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processed").value(2))
                .andExpect(jsonPath("$.data.skipped").value(0));

        assertThat(itemRepository.findById(a).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
        assertThat(itemRepository.findById(b).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("2. 批量驳回 1 条（带原因）→ 已驳回并记录原因")
    void batchRejectWithReason() throws Exception {
        Long id = create("批量驳回");
        mockMvc.perform(post("/api/admin/reviews/batch")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(id), "REJECT", "照片看不清")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processed").value(1));

        assertThat(itemRepository.findById(id).orElseThrow().getRejectReason()).isEqualTo("照片看不清");
    }

    @Test
    @DisplayName("3. 批量驳回未填原因 → 400/40001")
    void batchRejectWithoutReason() throws Exception {
        Long id = create("缺原因驳回");
        mockMvc.perform(post("/api/admin/reviews/batch")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(id), "REJECT", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("4. 一次提交 51 条 → 400/40001")
    void batchTooLarge() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            ids.add((long) (i + 1));
        }
        mockMvc.perform(post("/api/admin/reviews/batch")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(ids, "APPROVE", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("5. 学生调批量审核 → 403/40301")
    void studentCannotBatch() throws Exception {
        Long id = create("学生越权批量");
        mockMvc.perform(post("/api/admin/reviews/batch")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(id), "APPROVE", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("6. 非法动作 → 400/40001")
    void invalidAction() throws Exception {
        Long id = create("非法动作");
        mockMvc.perform(post("/api/admin/reviews/batch")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(id), "DELETE", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    private Long create(String title) throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "FOUND",
                                  "categoryId": %d,
                                  "locationId": %d,
                                  "title": "%s",
                                  "description": "批量审核测试描述",
                                  "eventTime": "2026-11-20T10:00:00",
                                  "contactName": "批量发布者",
                                  "contactPhone": "13800001001"
                                }
                                """.formatted(categoryId, locationId, title)))
                .andExpect(status().isOk());
        return itemRepository.findAll().stream()
                .filter(i -> i.getTitle().equals(title)).findFirst().orElseThrow().getId();
    }

    private String body(List<Long> ids, String action, String reason) {
        StringBuilder sb = new StringBuilder("{\"itemIds\":[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(ids.get(i));
        }
        sb.append("],\"action\":\"").append(action).append('"');
        if (reason != null) {
            sb.append(",\"reason\":\"").append(reason).append('"');
        }
        return sb.append('}').toString();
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
