package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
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
 * 按 skills/api-testing 的模板，为审核接口补「正常」与「状态不允许」两类用例。
 *
 * <p>为什么连真库：状态流转与 30 天过期时间都要落到 item 行上；
 * 「状态不允许」必须回查数据未被改动，只有真库能证明这一点。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReviewApproveIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser admin;
    private Item pendingItem;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典，请先执行 Flyway"));
        categoryId = category.getId();
        locationId = location.getId();

        String hash = passwordEncoder.encode("Test@1234");
        AppUser publisher = appUserRepository.saveAndFlush(newUser("9000201", "待审发布者", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000202", "测试审核员", "ADMIN", hash));

        pendingItem = itemRepository.saveAndFlush(newItem(publisher.getId()));
    }

    @Test
    @DisplayName("1. 正常：管理员审核通过 → 200/0，状态改为已公开并写入 30 天过期")
    void adminCanApprovePendingItem() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        Item reloaded = itemRepository.findById(pendingItem.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("PUBLISHED");
        assertThat(reloaded.getPublishedAt()).isNotNull();
        assertThat(reloaded.getExpireAt()).isNotNull();
        long days = ChronoUnit.DAYS.between(LocalDateTime.now(), reloaded.getExpireAt());
        assertThat(days).isBetween(29L, 30L);
    }

    @Test
    @DisplayName("2. 状态不允许：重复审核已公开的信息 → 409/40901，数据未被改动")
    void approvingPublishedItemIsRejected() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk());

        LocalDateTime firstPublishedAt = itemRepository.findById(pendingItem.getId())
                .orElseThrow().getPublishedAt();

        mockMvc.perform(post("/api/admin/reviews/" + pendingItem.getId() + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        Item reloaded = itemRepository.findById(pendingItem.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("PUBLISHED");
        assertThat(reloaded.getPublishedAt()).isEqualTo(firstPublishedAt);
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

    private Item newItem(Long publisherId) {
        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle("待审核的校园卡");
        item.setDescription("在图书馆一楼捡到，等待管理员审核");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("待审发布者");
        item.setContactPhone("13900000001");
        item.setStatus("PENDING_REVIEW");
        return item;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }
}
