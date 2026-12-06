package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.HandoverRepository;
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
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 交接表单（S-08 / I-02）接口测试。
 *
 * <p>覆盖：未填写时返回空视图、申请人写入后发布者可见、每次保存追加历史版本、
 * 非双方不可读写、管理员无 handover 权限、待处理状态不可填写、
 * 必填校验、匿名拒绝。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HandoverIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private HandoverRepository handoverRepository;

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
    private AppUser outsider;
    private AppUser admin;
    private Item item;
    private Claim claim;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典，请先执行 Flyway"));

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9200001", "发布者甲", "STUDENT", hash));
        claimant = appUserRepository.saveAndFlush(newUser("9200002", "认领人甲", "STUDENT", hash));
        outsider = appUserRepository.saveAndFlush(newUser("9200003", "路人乙", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9200004", "管理员甲", "ADMIN", hash));

        Item created = new Item();
        created.setPublisherId(publisher.getId());
        created.setType("FOUND");
        created.setCategoryId(category.getId());
        created.setLocationId(location.getId());
        created.setTitle("图书馆一楼捡到的校园卡");
        created.setDescription("卡面有姓名缩写，已交到服务台");
        created.setEventTime(LocalDateTime.now().minusDays(1));
        created.setContactName("发布者甲");
        created.setContactPhone("13900000002");
        created.setStatus("CLAIMING");
        created.setPublishedAt(LocalDateTime.now().minusDays(1));
        item = itemRepository.saveAndFlush(created);

        Claim createdClaim = new Claim();
        createdClaim.setItemId(item.getId());
        createdClaim.setClaimantId(claimant.getId());
        createdClaim.setFeatureDesc("卡套是深蓝色的，背面有一道划痕");
        createdClaim.setStatus("ACCEPTED");
        createdClaim.setAcceptedAt(LocalDateTime.now());
        createdClaim.setExpireAt(LocalDateTime.now().plusHours(48));
        claim = claimRepository.saveAndFlush(createdClaim);
    }

    @Test
    @DisplayName("1. 还没约定时返回 filled=false 的空视图，而不是 404")
    void emptyHandoverReturnsEmptyView() throws Exception {
        mockMvc.perform(get("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(claimant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.claimId").value(claim.getId()))
                .andExpect(jsonPath("$.data.filled").value(false))
                .andExpect(jsonPath("$.data.place").value(nullValue()));
    }

    @Test
    @DisplayName("2. 申请人填写后，发布者能读到同一份约定与填写人昵称")
    void claimantSavesAndPublisherReads() throws Exception {
        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", "图书馆一楼服务台", "带上学生证")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.filled").value(true))
                .andExpect(jsonPath("$.data.place").value("图书馆一楼服务台"))
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.updatedByNickname").value("认领人甲"));

        mockMvc.perform(get("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.place").value("图书馆一楼服务台"))
                .andExpect(jsonPath("$.data.handoverTime").value("2026-12-08 15:00:00"));
    }

    @Test
    @DisplayName("3. 双方各改一次 → 历史版本 2 条，最新在前，旧内容不被覆盖")
    void repeatedSaveAppendsHistory() throws Exception {
        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", "图书馆一楼服务台", null)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-09 10:30:00", "二食堂门口", "改到第二天上午")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.place").value("二食堂门口"))
                .andExpect(jsonPath("$.data.updatedByNickname").value("发布者甲"));

        mockMvc.perform(get("/api/claims/" + claim.getId() + "/handover/history")
                        .header("Authorization", bearer(claimant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].revisionNo").value(2))
                .andExpect(jsonPath("$.data[0].place").value("二食堂门口"))
                .andExpect(jsonPath("$.data[1].revisionNo").value(1))
                .andExpect(jsonPath("$.data[1].place").value("图书馆一楼服务台"));
    }

    @Test
    @DisplayName("4. 非双方查看交接表单 → 403 / 10007")
    void outsiderCannotRead() throws Exception {
        mockMvc.perform(get("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("5. 非双方填写交接表单 → 403 / 10007，且不落库")
    void outsiderCannotWrite() throws Exception {
        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(outsider))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", "图书馆", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));

        assertThat(handoverRepository.findByClaimId(claim.getId())).isEmpty();
    }

    @Test
    @DisplayName("6. 认领单还在待处理时不能填写 → 409 / 40901")
    void pendingClaimCannotBeFilled() throws Exception {
        claim.setStatus("PENDING");
        claimRepository.saveAndFlush(claim);

        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", "图书馆", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(handoverRepository.findByClaimId(claim.getId())).isEmpty();
    }

    @Test
    @DisplayName("7. 交接地点为空 → 400 / 40001")
    void blankPlaceRejected() throws Exception {
        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", " ", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("8. 匿名读写交接表单 → 401 / 40101")
    void anonymousRejected() throws Exception {
        mockMvc.perform(get("/api/claims/" + claim.getId() + "/handover"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));

        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", "图书馆", null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("9. 管理员没有 handover 权限点 → 403 / 40301（管理员不参与交接）")
    void adminCannotTouchHandover() throws Exception {
        mockMvc.perform(get("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        mockMvc.perform(put("/api/claims/" + claim.getId() + "/handover")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(handoverBody("2026-12-08 15:00:00", "图书馆", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    // ---------- 辅助方法 ----------

    private String handoverBody(String time, String place, String note) {
        return """
                {"handoverTime": "%s", "place": "%s", "note": %s}
                """.formatted(time, place, note == null ? "null" : "\"" + note + "\"");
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
