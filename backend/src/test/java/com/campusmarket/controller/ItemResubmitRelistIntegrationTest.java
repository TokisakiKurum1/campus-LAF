package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 「重新提交审核」与「重新上架」两个状态动作的接口测试。
 *
 * <p>为什么必须真库：这两条链路的价值就在"状态真的变了、驳回原因真的被清掉"，
 * 只 mock 仓储无法证明 {@code next()} 的迁移结果写回了行。</p>
 *
 * <p>错误码映射：非法流转 40901、非本人 10007、未登录 40101。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemResubmitRelistIntegrationTest {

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
    private AppUser other;

    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9400001", "发布者", hash));
        other = appUserRepository.saveAndFlush(newUser("9400002", "另一个学生", hash));
    }

    @Test
    @DisplayName("1. 正常：已驳回的信息重新提交 → 200，回到待审核且清空驳回原因")
    void resubmitRejectedItem() throws Exception {
        Item item = itemRepository.saveAndFlush(rejectedItem(publisher.getId()));

        mockMvc.perform(post("/api/items/" + item.getId() + "/resubmit")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        Item reloaded = itemRepository.findById(item.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo("PENDING_REVIEW");
        assertThat(reloaded.getRejectReason()).isNull();
    }

    @Test
    @DisplayName("2. 状态不允许：已公开的信息重新提交 → 409/40901")
    void cannotResubmitPublishedItem() throws Exception {
        Item item = itemRepository.saveAndFlush(itemWithStatus(publisher.getId(), "PUBLISHED"));

        mockMvc.perform(post("/api/items/" + item.getId() + "/resubmit")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("3. 不是本人：替别人重新提交 → 403/10007")
    void cannotResubmitOthersItem() throws Exception {
        Item item = itemRepository.saveAndFlush(rejectedItem(publisher.getId()));

        mockMvc.perform(post("/api/items/" + item.getId() + "/resubmit")
                        .header("Authorization", bearer(other)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));

        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus()).isEqualTo("REJECTED");
    }

    @Test
    @DisplayName("4. 未登录：不带令牌重新提交 → 401/40101")
    void anonymousCannotResubmit() throws Exception {
        Item item = itemRepository.saveAndFlush(rejectedItem(publisher.getId()));

        mockMvc.perform(post("/api/items/" + item.getId() + "/resubmit"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("5. 正常：已下架的信息重新上架 → 200，回到待审核")
    void relistTakenDownItem() throws Exception {
        Item item = itemRepository.saveAndFlush(itemWithStatus(publisher.getId(), "TAKEN_DOWN"));

        mockMvc.perform(post("/api/items/" + item.getId() + "/relist")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus()).isEqualTo("PENDING_REVIEW");
    }

    @Test
    @DisplayName("6. 状态不允许：未下架的信息重新上架 → 409/40901")
    void cannotRelistPublishedItem() throws Exception {
        Item item = itemRepository.saveAndFlush(itemWithStatus(publisher.getId(), "PUBLISHED"));

        mockMvc.perform(post("/api/items/" + item.getId() + "/relist")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("7. 不是本人：替别人重新上架 → 403/10007")
    void cannotRelistOthersItem() throws Exception {
        Item item = itemRepository.saveAndFlush(itemWithStatus(publisher.getId(), "TAKEN_DOWN"));

        mockMvc.perform(post("/api/items/" + item.getId() + "/relist")
                        .header("Authorization", bearer(other)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));

        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus()).isEqualTo("TAKEN_DOWN");
    }

    // ---------- 辅助方法 ----------

    private Item rejectedItem(Long publisherId) {
        Item item = itemWithStatus(publisherId, "REJECTED");
        item.setRejectReason("联系方式看不清，请重新上传");
        return item;
    }

    private Item itemWithStatus(Long publisherId, String status) {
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
        if ("PUBLISHED".equals(status) || "TAKEN_DOWN".equals(status)) {
            item.setPublishedAt(LocalDateTime.now().minusDays(1));
        }
        return item;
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
