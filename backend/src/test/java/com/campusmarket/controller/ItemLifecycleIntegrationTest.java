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
import com.campusmarket.service.ItemService;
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
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 失物信息生命周期：关闭 / 复制再发布 / 续期 / 定时过期。
 *
 * <p>连真库的原因：这四条都同时改 item 与 attachment 两张表，且依赖当前状态与到期时间，
 * mock 只能证明"调用了方法"，证明不了状态机与级联数据是对的。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemLifecycleIntegrationTest {

    private static final String IMAGE_A = "/uploads/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.png";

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
    @Autowired
    private ItemService itemService;

    private AppUser owner;
    private AppUser other;
    private AppUser admin;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典，请先执行 Flyway"));
        categoryId = category.getId();
        locationId = location.getId();

        String hash = passwordEncoder.encode("Test@1234");
        owner = appUserRepository.saveAndFlush(newUser("9000701", "生命周期发布者", "STUDENT", hash));
        other = appUserRepository.saveAndFlush(newUser("9000702", "生命周期路人", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000703", "生命周期管理员", "ADMIN", hash));
    }

    @Test
    @DisplayName("1. 关闭已公开且无进行中认领的信息 → 200，状态已关闭并记录原因")
    void closePublishedItem() throws Exception {
        Long itemId = createAndApprove();

        mockMvc.perform(post("/api/items/" + itemId + "/close")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"东西已经找到了\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        Item closed = itemRepository.findById(itemId).orElseThrow();
        assertThat(closed.getCloseReason()).isEqualTo("东西已经找到了");
    }

    @Test
    @DisplayName("2. 有进行中的认领申请时关闭 → 409/40901，状态不变")
    void cannotCloseWithActiveClaim() throws Exception {
        Long itemId = createAndApprove();
        applyClaim(itemId, other, "蓝色杯身贴纸");

        mockMvc.perform(post("/api/items/" + itemId + "/close")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(itemRepository.findById(itemId).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("3. 非发布者关闭 → 403/10007")
    void onlyOwnerCanClose() throws Exception {
        Long itemId = createAndApprove();
        mockMvc.perform(post("/api/items/" + itemId + "/close")
                        .header("Authorization", bearer(other)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("4. 已关闭的信息复制再发布 → 新记录待审核，图片一并复制")
    void duplicateClosedItem() throws Exception {
        Long itemId = createAndApprove();
        mockMvc.perform(post("/api/items/" + itemId + "/close")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk());

        long before = itemRepository.count();
        mockMvc.perform(post("/api/items/" + itemId + "/duplicate")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.images", hasSize(1)));

        assertThat(itemRepository.count()).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("5. 已公开的信息不能直接复制 → 409/40901")
    void cannotDuplicatePublishedItem() throws Exception {
        Long itemId = createAndApprove();
        mockMvc.perform(post("/api/items/" + itemId + "/duplicate")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    @DisplayName("6. 到期前 3 天内续期 → 200，到期时间顺延 30 天")
    void renewNearExpiry() throws Exception {
        Long itemId = createAndApprove();
        Item item = itemRepository.findById(itemId).orElseThrow();
        item.setExpireAt(LocalDateTime.now().plusDays(1));
        itemRepository.saveAndFlush(item);

        mockMvc.perform(post("/api/items/" + itemId + "/renew")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk());
        assertThat(itemRepository.findById(itemId).orElseThrow().getExpireAt())
                .isAfter(LocalDateTime.now().plusDays(29));
    }

    @Test
    @DisplayName("7. 离到期还早时续期 → 409/40901")
    void cannotRenewTooEarly() throws Exception {
        Long itemId = createAndApprove();
        mockMvc.perform(post("/api/items/" + itemId + "/renew")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    @DisplayName("8. 过期扫描：已过期的公开信息置为已过期，未过期的保持不动")
    void expireOverdueItems() throws Exception {
        Long expiredId = createAndApprove();
        Long freshId = createAndApprove();

        Item expired = itemRepository.findById(expiredId).orElseThrow();
        expired.setExpireAt(LocalDateTime.now().minusMinutes(1));
        itemRepository.saveAndFlush(expired);

        assertThat(itemService.expireOverdue()).isEqualTo(1);
        assertThat(itemRepository.findById(expiredId).orElseThrow().getStatus()).isEqualTo("EXPIRED");
        assertThat(itemRepository.findById(freshId).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("9. 公开详情：已过期但未公开的信息不可见")
    void expiredItemHiddenFromPublic() throws Exception {
        Long itemId = createAndApprove();
        Item item = itemRepository.findById(itemId).orElseThrow();
        item.setStatus("EXPIRED");
        itemRepository.saveAndFlush(item);

        mockMvc.perform(get("/api/items/" + itemId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    private Long createAndApprove() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isOk());
        Long itemId = itemRepository.findAll().stream()
                .max(java.util.Comparator.comparing(Item::getId)).orElseThrow().getId();
        mockMvc.perform(post("/api/admin/reviews/" + itemId + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
        return itemId;
    }

    private void applyClaim(Long itemId, AppUser claimant, String feature) throws Exception {
        mockMvc.perform(post("/api/items/" + itemId + "/claims")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"featureDesc\":\"" + feature + "\"}"))
                .andExpect(status().isOk());
    }

    private String body() {
        return """
                {
                  "type": "FOUND",
                  "categoryId": %d,
                  "locationId": %d,
                  "title": "捡到一个水杯",
                  "description": "图书馆一楼自习桌上捡到，杯身贴着蓝色贴纸",
                  "eventTime": "2026-11-30T09:00:00",
                  "contactName": "生命周期发布者",
                  "contactPhone": "13800000701",
                  "images": ["%s"]
                }
                """.formatted(categoryId, locationId, IMAGE_A);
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
