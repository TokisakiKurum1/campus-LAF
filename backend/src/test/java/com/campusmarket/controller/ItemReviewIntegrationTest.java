package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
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
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 审核写接口：驳回原因必填、状态变更、审计落库、下架联动认领单失效。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemReviewIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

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

    private AppUser admin;
    private AppUser student;
    private Item pendingItem;
    private Item publishedItem;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典"));
        categoryId = category.getId();
        locationId = location.getId();

        String hash = passwordEncoder.encode("Test@1234");
        AppUser publisher = appUserRepository.saveAndFlush(newUser("9000401", "审核测试发布者", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000402", "审核测试管理员", "ADMIN", hash));
        student = appUserRepository.saveAndFlush(newUser("9000403", "审核测试学生", "STUDENT", hash));

        pendingItem = itemRepository.saveAndFlush(newItem(publisher.getId(), "待审核的校园卡", "PENDING_REVIEW"));
        publishedItem = itemRepository.saveAndFlush(newItem(publisher.getId(), "已公开的校园卡", "PUBLISHED"));
    }

    @Test
    @DisplayName("1. 驳回原因为空：400/40001，状态不变且不写审计")
    void rejectWithoutReasonIsRejected() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        Item reloaded = itemRepository.findById(pendingItem.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("PENDING_REVIEW");
        assertThat(reloaded.getRejectReason()).isNull();
        assertThat(auditLogRepository.count()).isZero();
    }

    @Test
    @DisplayName("2. 正常驳回：200，状态已驳回并写原因与审计")
    void rejectWithReason() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"照片与描述无法对应\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        Item reloaded = itemRepository.findById(pendingItem.getId()).orElseThrow();
        assertThat(reloaded.getRejectReason()).isEqualTo("照片与描述无法对应");
        assertThat(auditLogRepository.count()).isEqualTo(1);
        assertThat(auditLogRepository.findAll().get(0).getAction()).isEqualTo("ITEM_REJECT");
    }

    @Test
    @DisplayName("3. 审核通过：200/已公开，写 30 天过期与审计")
    void approveWritesAuditAndExpireAt() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        Item reloaded = itemRepository.findById(pendingItem.getId()).orElseThrow();
        assertThat(reloaded.getPublishedAt()).isNotNull();
        assertThat(ChronoUnit.DAYS.between(LocalDateTime.now(), reloaded.getExpireAt())).isBetween(29L, 30L);
        assertThat(auditLogRepository.count()).isEqualTo(1);
        assertThat(auditLogRepository.findAll().get(0).getAction()).isEqualTo("ITEM_APPROVE");
    }

    @Test
    @DisplayName("4. 违规下架：200/已下架，进行中的认领单一起失效")
    void takedownInvalidatesPendingClaims() throws Exception {
        Claim claim = new Claim();
        claim.setItemId(publishedItem.getId());
        claim.setClaimantId(student.getId());
        claim.setStatus("PENDING");
        claim.setFeatureDesc("校园卡背面有手写名字");
        claim.setExpireAt(LocalDateTime.now().plusHours(48));
        claimRepository.saveAndFlush(claim);

        mockMvc.perform(post("/api/admin/items/" + publishedItem.getId() + "/takedown")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"涉嫌发布不实信息\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("TAKEN_DOWN"));

        Claim reloaded = claimRepository.findById(claim.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("EXPIRED");
        assertThat(reloaded.getInvalidReason()).isEqualTo("ITEM_TAKEN_DOWN");
        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .containsExactly("ITEM_TAKEDOWN");
    }

    @Test
    @DisplayName("5. 学生调用审核接口：403/40301（接口级权限）")
    void studentCannotApprove() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/approve")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        assertThat(itemRepository.findById(pendingItem.getId()).orElseThrow().getStatus())
                .isEqualTo("PENDING_REVIEW");
    }

    @Test
    @DisplayName("6. 下架原因为空：400/40001，状态不变")
    void takedownWithoutReasonIsRejected() throws Exception {
        mockMvc.perform(post("/api/admin/items/" + publishedItem.getId() + "/takedown")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        assertThat(itemRepository.findById(publishedItem.getId()).orElseThrow().getStatus())
                .isEqualTo("PUBLISHED");
    }

    // ---------- 辅助方法 ----------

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

    private Item newItem(Long publisherId, String title, String status) {
        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle(title);
        item.setDescription(title + "，测试数据");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("发布者");
        item.setContactPhone("13900000002");
        item.setStatus(status);
        if ("PUBLISHED".equals(status)) {
            item.setPublishedAt(LocalDateTime.now().minusHours(1));
            item.setExpireAt(LocalDateTime.now().plusDays(30));
        }
        return item;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }
}
