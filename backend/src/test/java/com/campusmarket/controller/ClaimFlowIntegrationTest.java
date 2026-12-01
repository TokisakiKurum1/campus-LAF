package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.security.JwtService;
import com.campusmarket.service.ClaimService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认领单全流程集成测试（对应需求里的"订单"模块）。
 *
 * <p>覆盖：发起申请、不能认领自己的信息、非公开信息不可认领、重复申请、
 * 发布者确认后其余申请自动取消（竞单场景）、非发布者不能确认、双确认完成、
 * 第三方不可查看、48 小时超时失效与超时自动完成。</p>
 *
 * <p>错误码：参数/业务校验 40001、状态不允许 40901、重复 40903、
 * 非本人 10007、接口权限不足 40301。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClaimFlowIntegrationTest {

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
    private ClaimService claimService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser publisher;
    private AppUser buyerA;
    private AppUser buyerB;
    private AppUser outsider;
    private AppUser admin;

    private Item item;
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
        publisher = appUserRepository.saveAndFlush(newUser("9100001", "发布者", "STUDENT", hash));
        buyerA = appUserRepository.saveAndFlush(newUser("9100002", "认领人甲", "STUDENT", hash));
        buyerB = appUserRepository.saveAndFlush(newUser("9100003", "认领人乙", "STUDENT", hash));
        outsider = appUserRepository.saveAndFlush(newUser("9100004", "路人丙", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9100005", "管理员甲", "ADMIN", hash));

        item = itemRepository.saveAndFlush(newItem(publisher.getId(), "PUBLISHED"));
    }

    @Test
    @DisplayName("1. 发起认领成功，信息仍为已公开（等发布者确认才变认领中）")
    void buyerCanApplyAndItemStaysPublished() throws Exception {
        mockMvc.perform(post("/api/items/" + item.getId() + "/claims")
                        .header("Authorization", bearer(buyerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claimBody("卡套是深蓝色的，背面有一道划痕")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.expireAt").isNotEmpty());

        Item reloaded = itemRepository.findById(item.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("PUBLISHED");
        assertThat(pendingClaims()).hasSize(1);
    }

    @Test
    @DisplayName("2. 不能认领自己发布的信息 → 400 + 40001")
    void cannotApplyOwnItem() throws Exception {
        mockMvc.perform(post("/api/items/" + item.getId() + "/claims")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claimBody("这是我自己发的")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("3. 信息不是已公开状态时不可认领 → 409 + 40901")
    void cannotApplyUnpublishedItem() throws Exception {
        Item pendingReview = newItem(publisher.getId(), "PENDING_REVIEW");
        pendingReview.setTitle("还在审核中的信息");
        pendingReview = itemRepository.saveAndFlush(pendingReview);

        mockMvc.perform(post("/api/items/" + pendingReview.getId() + "/claims")
                        .header("Authorization", bearer(buyerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claimBody("想认领审核中的信息")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    @DisplayName("4. 同一买家对同一信息重复发起进行中的申请 → 409 + 40903")
    void duplicatePendingClaimRejected() throws Exception {
        createClaim(buyerA, "第一次申请");

        mockMvc.perform(post("/api/items/" + item.getId() + "/claims")
                        .header("Authorization", bearer(buyerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claimBody("第二次申请")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40903));
    }

    @Test
    @DisplayName("5. 两个买家同时申请，发布者确认其一后另一个自动取消（竞单核心场景）")
    void acceptOneCancelsTheOther() throws Exception {
        Claim claimA = createClaim(buyerA, "我先来的，卡套深蓝");
        Claim claimB = createClaim(buyerB, "我也丢了一张，卡号尾号 37");
        assertThat(pendingClaims()).hasSize(2);

        mockMvc.perform(post("/api/claims/" + claimA.getId() + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.acceptedAt").isNotEmpty());

        Item reloadedItem = itemRepository.findById(item.getId()).orElseThrow();
        assertThat(reloadedItem.getStatus()).isEqualTo("CLAIMING");

        Claim cancelled = claimRepository.findById(claimB.getId()).orElseThrow();
        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
        assertThat(cancelled.getCancelReason()).isEqualTo("该信息已被其他申请人确认");

        Claim accepted = claimRepository.findById(claimA.getId()).orElseThrow();
        assertThat(accepted.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("6. 非发布者不能确认认领 → 403 + 10007")
    void nonPublisherCannotAccept() throws Exception {
        Claim claim = createClaim(buyerA, "我丢的");

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/accept")
                        .header("Authorization", bearer(buyerB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("7. 双方各确认一次才完成，信息变已归还")
    void bothSidesConfirmCompletes() throws Exception {
        Claim claim = createClaim(buyerA, "卡套深蓝");
        accept(claim.getId(), publisher);

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/confirm")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.publisherConfirmedAt").isNotEmpty());

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/confirm")
                        .header("Authorization", bearer(buyerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.completedAt").isNotEmpty());

        Item reloaded = itemRepository.findById(item.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("RETURNED");
    }

    @Test
    @DisplayName("8. 认领单详情只有买卖双方与管理员能看")
    void onlyPartiesAndAdminCanReadClaim() throws Exception {
        Claim claim = createClaim(buyerA, "卡套深蓝");

        mockMvc.perform(get("/api/claims/" + claim.getId())
                        .header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));

        mockMvc.perform(get("/api/claims/" + claim.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(claim.getId()));

        mockMvc.perform(get("/api/claims/" + claim.getId())
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("9. 超过 48 小时未处理 → 已失效（TIMEOUT）")
    void overdueClaimExpires() throws Exception {
        Claim claim = createClaim(buyerA, "一直没人理");
        claim.setExpireAt(LocalDateTime.now().minusMinutes(1));
        claimRepository.saveAndFlush(claim);

        int handled = claimService.expireOverdue();

        assertThat(handled).isEqualTo(1);
        Claim expired = claimRepository.findById(claim.getId()).orElseThrow();
        assertThat(expired.getStatus()).isEqualTo("EXPIRED");
        assertThat(expired.getInvalidReason()).isEqualTo("TIMEOUT");
    }

    @Test
    @DisplayName("10. 一方确认后 48 小时未响应 → 自动完成，信息变已归还")
    void acceptedClaimAutoCompletes() throws Exception {
        Claim claim = createClaim(buyerA, "卡套深蓝");
        claim.setStatus("ACCEPTED");
        claim.setAcceptedAt(LocalDateTime.now().minusDays(3));
        claim.setPublisherConfirmedAt(LocalDateTime.now().minusHours(49));
        claimRepository.saveAndFlush(claim);
        item.setStatus("CLAIMING");
        itemRepository.saveAndFlush(item);

        int completed = claimService.autoCompleteOverdue();

        assertThat(completed).isEqualTo(1);
        Claim done = claimRepository.findById(claim.getId()).orElseThrow();
        assertThat(done.getStatus()).isEqualTo("COMPLETED");
        assertThat(done.isAutoCompleted()).isTrue();
        assertThat(done.getCompletedAt()).isNotNull();
        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus()).isEqualTo("RETURNED");
    }

    @Test
    @DisplayName("11. 接受一条已超时未处理的申请 → 409/40901（不依赖定时任务已跑）")
    void cannotAcceptExpiredClaim() throws Exception {
        Claim claim = createClaim(buyerA, "刚创建就已过期");
        claim.setExpireAt(LocalDateTime.now().minusMinutes(1));
        claimRepository.saveAndFlush(claim);

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    @DisplayName("12. 我的认领单 role 只能是 buyer/seller，其他值 → 400/40001")
    void invalidMineRoleRejected() throws Exception {
        mockMvc.perform(get("/api/claims/mine")
                        .param("role", "admin")
                        .header("Authorization", bearer(buyerA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    // ---------- 辅助方法 ----------

    private Claim createClaim(AppUser buyer, String featureDesc) throws Exception {
        mockMvc.perform(post("/api/items/" + item.getId() + "/claims")
                        .header("Authorization", bearer(buyer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claimBody(featureDesc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        return pendingClaims().stream()
                .filter(claim -> claim.getClaimantId().equals(buyer.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("认领单未创建成功"));
    }

    private void accept(Long claimId, AppUser publisherUser) throws Exception {
        mockMvc.perform(post("/api/claims/" + claimId + "/accept")
                        .header("Authorization", bearer(publisherUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    private List<Claim> pendingClaims() {
        return claimRepository.findByItemIdAndStatus(item.getId(), "PENDING");
    }

    private String claimBody(String featureDesc) {
        return """
                {"featureDesc": "%s"}
                """.formatted(featureDesc);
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

    private Item newItem(Long publisherId, String status) {
        Item created = new Item();
        created.setPublisherId(publisherId);
        created.setType("FOUND");
        created.setCategoryId(categoryId);
        created.setLocationId(locationId);
        created.setTitle("图书馆一楼捡到的校园卡");
        created.setDescription("卡面有姓名缩写，已交到服务台");
        created.setEventTime(LocalDateTime.now().minusDays(1));
        created.setContactName("发布者");
        created.setContactPhone("13900000001");
        created.setStatus(status);
        created.setPublishedAt(LocalDateTime.now().minusDays(1));
        return created;
    }
}
