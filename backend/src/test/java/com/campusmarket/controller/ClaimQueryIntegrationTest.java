package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认领单的三个查询入口：收到的申请列表、我的认领单（买/卖视角）、单条详情。
 *
 * <p>查询类接口的核心风险是"数据范围"，分页与可见性只有真库 + 真实数据才测得准，
 * 因此统一走 test profile。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClaimQueryIntegrationTest {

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

    private AppUser publisher;
    private AppUser buyerA;
    private AppUser buyerB;

    private Item item;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Long categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        Long locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9600001", "发布者", hash));
        buyerA = appUserRepository.saveAndFlush(newUser("9600002", "认领人甲", hash));
        buyerB = appUserRepository.saveAndFlush(newUser("9600003", "认领人乙", hash));

        item = itemRepository.saveAndFlush(newItem(publisher.getId(), categoryId, locationId));
        claimRepository.saveAndFlush(pendingClaim(item.getId(), buyerA.getId()));
        claimRepository.saveAndFlush(pendingClaim(item.getId(), buyerB.getId()));
    }

    @Test
    @DisplayName("1. 正常：发布者查看收到的申请 → 200，两条都在")
    void publisherSeesReceivedClaims() throws Exception {
        mockMvc.perform(get("/api/items/" + item.getId() + "/claims")
                        .header("Authorization", bearer(publisher))
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(2));
    }

    @Test
    @DisplayName("2. 不是发布者：申请人查看收到的申请 → 403/10007")
    void claimantCannotSeeReceivedClaims() throws Exception {
        mockMvc.perform(get("/api/items/" + item.getId() + "/claims")
                        .header("Authorization", bearer(buyerA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("3. 未登录：匿名查看收到的申请 → 401/40101")
    void anonymousCannotSeeReceivedClaims() throws Exception {
        mockMvc.perform(get("/api/items/" + item.getId() + "/claims"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("4. 我的认领单：买家视角只返回自己发起的 → 1 条")
    void buyerSeesOwnClaims() throws Exception {
        mockMvc.perform(get("/api/claims/mine")
                        .header("Authorization", bearer(buyerA))
                        .param("role", "buyer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].claimantId").value(buyerA.getId()));
    }

    @Test
    @DisplayName("5. 我的认领单：卖家视角返回自己收到的全部 → 2 条")
    void publisherSeesSellerSideClaims() throws Exception {
        mockMvc.perform(get("/api/claims/mine")
                        .header("Authorization", bearer(publisher))
                        .param("role", "seller"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    @DisplayName("6. 资源不存在：查看不存在的认领单 → 404/40401")
    void unknownClaimReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/claims/99999999")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    @DisplayName("7. 未登录：匿名查看认领单详情 → 401/40101")
    void anonymousCannotSeeClaimDetail() throws Exception {
        Long claimId = claimRepository.findByItemIdAndStatus(item.getId(), "PENDING").getFirst().getId();

        mockMvc.perform(get("/api/claims/" + claimId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("8. 未登录：匿名查看我的认领单 → 401/40101")
    void anonymousCannotSeeMyClaims() throws Exception {
        mockMvc.perform(get("/api/claims/mine").param("role", "buyer"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    // ---------- 辅助方法 ----------

    private Claim pendingClaim(Long itemId, Long claimantId) {
        Claim claim = new Claim();
        claim.setItemId(itemId);
        claim.setClaimantId(claimantId);
        claim.setFeatureDesc("卡套是深蓝色的，背面有一道划痕");
        claim.setStatus("PENDING");
        claim.setExpireAt(LocalDateTime.now().plusHours(48));
        return claim;
    }

    private Item newItem(Long publisherId, Long categoryId, Long locationId) {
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
        created.setStatus("PUBLISHED");
        created.setPublishedAt(LocalDateTime.now().minusDays(1));
        return created;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }

    private AppUser newUser(String studentNo, String nickname, String hash) {
        AppUser user = new AppUser();
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        user.setPasswordHash(hash);
        user.setRole("STUDENT");
        user.setStatus("ACTIVE");
        user.setVerifiedAt(LocalDateTime.now());
        return user;
    }
}
