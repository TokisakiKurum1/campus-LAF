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
 * 认领单的三个"结束动作"：拒绝、撤回、取消交接。
 *
 * <p>这三条链路都在改状态 + 写原因字段，用真库才能验证状态与原因确实落到了行上；
 * 取消交接还会联动失物信息从「认领中」回到「已公开」，同样只有真库能证明。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClaimActionIntegrationTest {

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
    private AppUser claimant;
    private AppUser outsider;

    private Item publishedItem;
    private Item claimingItem;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Long categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        Long locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9500001", "发布者", "STUDENT", hash));
        claimant = appUserRepository.saveAndFlush(newUser("9500002", "认领人", "STUDENT", hash));
        outsider = appUserRepository.saveAndFlush(newUser("9500003", "路人", "STUDENT", hash));

        publishedItem = itemRepository.saveAndFlush(newItem(publisher.getId(), categoryId, locationId, "PUBLISHED"));
        claimingItem = itemRepository.saveAndFlush(newItem(publisher.getId(), categoryId, locationId, "CLAIMING"));
    }

    @Test
    @DisplayName("1. 正常：发布者拒绝待处理申请 → 200，状态已拒绝并记录原因")
    void publisherCanRejectPendingClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(pendingClaim(publishedItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/reject")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"描述与实物不符\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("描述与实物不符"));
    }

    @Test
    @DisplayName("2. 参数错误：拒绝原因为空 → 400/40001，状态不变")
    void rejectWithoutReasonIsRejected() throws Exception {
        Claim claim = claimRepository.saveAndFlush(pendingClaim(publishedItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/reject")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        assertThat(claimRepository.findById(claim.getId()).orElseThrow().getStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("3. 不是本人：申请人自己去拒绝 → 403/10007")
    void claimantCannotRejectOwnClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(pendingClaim(publishedItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/reject")
                        .header("Authorization", bearer(claimant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"随便拒绝\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("4. 状态不允许：拒绝一条已接受的申请 → 409/40901")
    void cannotRejectAcceptedClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(acceptedClaim(claimingItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/reject")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"已经确认过了\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(claimRepository.findById(claim.getId()).orElseThrow().getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("5. 正常：申请人撤回待处理申请 → 200，状态已取消并记录撤回原因")
    void claimantCanWithdrawPendingClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(pendingClaim(publishedItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/withdraw")
                        .header("Authorization", bearer(claimant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelReason").value("申请人主动撤回"));
    }

    @Test
    @DisplayName("6. 不是本人：发布者替申请人撤回 → 403/10007")
    void publisherCannotWithdrawClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(pendingClaim(publishedItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/withdraw")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("7. 状态不允许：撤回已接受的申请 → 409/40901")
    void cannotWithdrawAcceptedClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(acceptedClaim(claimingItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/withdraw")
                        .header("Authorization", bearer(claimant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(claimRepository.findById(claim.getId()).orElseThrow().getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("8. 正常：双方取消已接受的交接 → 200，信息从认领中回到已公开")
    void partyCanCancelAcceptedClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(acceptedClaim(claimingItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/cancel")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"约不上时间\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelReason").value("约不上时间"));

        assertThat(itemRepository.findById(claimingItem.getId()).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("9. 状态不允许：取消一条还没被接受的申请 → 409/40901")
    void cannotCancelPendingClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(pendingClaim(publishedItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/cancel")
                        .header("Authorization", bearer(claimant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(claimRepository.findById(claim.getId()).orElseThrow().getStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("10. 不是本人：路人取消别人的交接 → 403/10007")
    void outsiderCannotCancelClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(acceptedClaim(claimingItem.getId(), claimant.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/cancel")
                        .header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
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

    private Claim acceptedClaim(Long itemId, Long claimantId) {
        Claim claim = pendingClaim(itemId, claimantId);
        claim.setStatus("ACCEPTED");
        claim.setAcceptedAt(LocalDateTime.now());
        return claim;
    }

    private Item newItem(Long publisherId, Long categoryId, Long locationId, String status) {
        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle("图书馆一楼捡到的校园卡");
        item.setDescription("卡面有姓名缩写，已交到服务台");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("发布者");
        item.setContactPhone("13900000001");
        item.setStatus(status);
        item.setPublishedAt(LocalDateTime.now().minusDays(1));
        return item;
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
