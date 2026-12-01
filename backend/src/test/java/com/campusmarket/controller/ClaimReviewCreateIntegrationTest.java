package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ClaimReviewRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 提交评价接口的集成测试（对应需求里的"订单评价"）。
 *
 * <p>覆盖：申请人评价已完成认领单、发布者不能评价、未完成不能评价、重复评价、
 * 评分越界、内容超长、匿名、管理员无此权限。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClaimReviewCreateIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private ClaimReviewRepository claimReviewRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser publisher;
    private AppUser claimant;
    private AppUser otherStudent;
    private AppUser admin;
    private Item item;
    private Claim completedClaim;

    @BeforeEach
    void setUp() {
        claimReviewRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典，请先执行 Flyway"));

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9200001", "发布者甲", "STUDENT", hash));
        claimant = appUserRepository.saveAndFlush(newUser("9200002", "认领人乙", "STUDENT", hash));
        otherStudent = appUserRepository.saveAndFlush(newUser("9200003", "旁观者丙", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9200004", "管理员丁", "ADMIN", hash));

        item = itemRepository.saveAndFlush(newItem(publisher.getId(), category.getId(), location.getId()));
        completedClaim = claimRepository.saveAndFlush(newClaim(item.getId(), claimant.getId(), "COMPLETED"));
    }

    @Test
    @DisplayName("1. 申请人评价已完成的认领单：200，写入被评价人为发布者")
    void claimantCanReviewCompletedClaim() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "交接很守时，物品描述也准确")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.rating").value(5))
                .andExpect(jsonPath("$.data.content").value("交接很守时，物品描述也准确"))
                .andExpect(jsonPath("$.data.reviewerNickname").value("认领人乙"))
                .andExpect(jsonPath("$.data.createdAt").exists());

        var saved = claimReviewRepository.findByRevieweeIdOrderByCreatedAtDescIdDesc(
                publisher.getId(), org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(saved.getTotalElements()).isEqualTo(1);
        assertThat(saved.getContent().get(0).getRevieweeId()).isEqualTo(publisher.getId());
        assertThat(saved.getContent().get(0).getItemId()).isEqualTo(item.getId());
    }

    @Test
    @DisplayName("2. 发布者不能评价：403 / 10007")
    void publisherCannotReview() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "自评")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("3. 未完成的认领单不能评价：409 / 40901")
    void onlyCompletedClaimCanBeReviewed() throws Exception {
        Claim pending = claimRepository.saveAndFlush(newClaim(item.getId(), claimant.getId(), "PENDING"));

        mockMvc.perform(post("/api/claims/" + pending.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(4, "还没交接完")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    @DisplayName("4. 重复评价：409 / 40903")
    void duplicateReviewRejected() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "第一次评价")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(1, "第二次评价")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40903));
    }

    @Test
    @DisplayName("5. 评分必须是 1~5：0 与 6 都被拒绝 400 / 40001")
    void ratingMustBeBetweenOneAndFive() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(0, "太低")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(6, "太高")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("6. 内容超过 200 字：400 / 40001")
    void contentTooLongRejected() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "很".repeat(201))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("7. 匿名不能评价：401 / 40101")
    void anonymousRejected() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "匿名")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("8. 管理员没有评价权限：403 / 40301")
    void adminRejected() throws Exception {
        mockMvc.perform(post("/api/claims/" + completedClaim.getId() + "/reviews")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "管理员评价")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    // ---------- 辅助方法 ----------

    private String reviewBody(int rating, String content) {
        return """
                {"rating": %d, "content": "%s"}
                """.formatted(rating, content);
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

    private Item newItem(Long publisherId, Long categoryId, Long locationId) {
        Item created = new Item();
        created.setPublisherId(publisherId);
        created.setType("FOUND");
        created.setCategoryId(categoryId);
        created.setLocationId(locationId);
        created.setTitle("图书馆一楼捡到的校园卡");
        created.setDescription("卡面有姓名缩写");
        created.setEventTime(LocalDateTime.now().minusDays(1));
        created.setContactName("发布者甲");
        created.setContactPhone("13900000001");
        created.setStatus("RETURNED");
        created.setPublishedAt(LocalDateTime.now().minusDays(3));
        return created;
    }

    private Claim newClaim(Long itemId, Long claimantId, String status) {
        Claim claim = new Claim();
        claim.setItemId(itemId);
        claim.setClaimantId(claimantId);
        claim.setStatus(status);
        claim.setFeatureDesc("卡套是深蓝色的，背面有一道划痕");
        claim.setAcceptedAt(LocalDateTime.now().minusDays(2));
        if ("COMPLETED".equals(status)) {
            claim.setCompletedAt(LocalDateTime.now().minusDays(1));
            claim.setPublisherConfirmedAt(LocalDateTime.now().minusDays(1));
            claim.setClaimantConfirmedAt(LocalDateTime.now().minusDays(1));
        }
        return claim;
    }
}
