package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.ClaimReview;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 查询某人收到评价的集成测试。
 *
 * <p>覆盖：公开可访问、按时间倒序、分页、未知用户 404、无评价返回空、
 * 响应不含手机号等联系方式。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublisherReviewListIntegrationTest {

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
    private AppUser buyerOne;
    private AppUser buyerTwo;
    private AppUser buyerThree;
    private AppUser stranger;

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
        publisher = appUserRepository.saveAndFlush(newUser("9300001", "发布者甲", "STUDENT", hash, "13900000001"));
        buyerOne = appUserRepository.saveAndFlush(newUser("9300002", "认领人乙", "STUDENT", hash, "13900000002"));
        buyerTwo = appUserRepository.saveAndFlush(newUser("9300003", "认领人丙", "STUDENT", hash, "13900000003"));
        buyerThree = appUserRepository.saveAndFlush(newUser("9300004", "认领人丁", "STUDENT", hash, "13900000004"));
        stranger = appUserRepository.saveAndFlush(newUser("9300005", "路人戊", "STUDENT", hash, "13900000005"));

        // 三条已完成认领单，分别由三个人评价，评分 3 / 4 / 5
        createReview(buyerOne, 3, "物品和描述一致", category.getId(), location.getId());
        createReview(buyerTwo, 4, "约在图书馆，交接顺利", category.getId(), location.getId());
        createReview(buyerThree, 5, "非常准时，还会再来认领", category.getId(), location.getId());
    }

    @Test
    @DisplayName("1. 匿名可查询，按时间倒序返回三条评价")
    void publicCanListReviews() throws Exception {
        mockMvc.perform(get("/api/users/" + publisher.getId() + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content.length()").value(3))
                .andExpect(jsonPath("$.data.content[0].rating").value(5))
                .andExpect(jsonPath("$.data.content[0].content").value("非常准时，还会再来认领"))
                .andExpect(jsonPath("$.data.content[0].reviewerNickname").value("认领人丁"))
                .andExpect(jsonPath("$.data.content[2].rating").value(3));
    }

    @Test
    @DisplayName("2. 分页：page=2&pageSize=2 返回第 2 页 1 条")
    void paginationWorks() throws Exception {
        mockMvc.perform(get("/api/users/" + publisher.getId() + "/reviews")
                        .param("page", "2")
                        .param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].rating").value(3));
    }

    @Test
    @DisplayName("3. pageSize 超过上限被压到 50")
    void pageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/users/" + publisher.getId() + "/reviews")
                        .param("pageSize", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(50));
    }

    @Test
    @DisplayName("4. 未知用户：404 / 40401")
    void unknownUserReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/users/99999999/reviews"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    @DisplayName("5. 没有收到过评价的用户返回空列表")
    void userWithoutReviewsReturnsEmpty() throws Exception {
        mockMvc.perform(get("/api/users/" + stranger.getId() + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.content.length()").value(0));
    }

    @Test
    @DisplayName("6. 响应不包含手机号、学号等隐私字段")
    void responseHasNoContactInfo() throws Exception {
        mockMvc.perform(get("/api/users/" + publisher.getId() + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].studentNo").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].reviewerPhone").doesNotExist());
    }

    // ---------- 辅助方法 ----------

    private void createReview(AppUser reviewer, int rating, String content, Long categoryId, Long locationId) {
        Item item = itemRepository.saveAndFlush(newItem(categoryId, locationId));
        Claim claim = new Claim();
        claim.setItemId(item.getId());
        claim.setClaimantId(reviewer.getId());
        claim.setStatus("COMPLETED");
        claim.setFeatureDesc("卡套是深蓝色的，背面有一道划痕");
        claim.setAcceptedAt(LocalDateTime.now().minusDays(3));
        claim.setCompletedAt(LocalDateTime.now().minusDays(2));
        claim.setPublisherConfirmedAt(LocalDateTime.now().minusDays(2));
        claim.setClaimantConfirmedAt(LocalDateTime.now().minusDays(2));
        Claim savedClaim = claimRepository.saveAndFlush(claim);

        ClaimReview review = new ClaimReview();
        review.setClaimId(savedClaim.getId());
        review.setItemId(item.getId());
        review.setReviewerId(reviewer.getId());
        review.setRevieweeId(publisher.getId());
        review.setRating(rating);
        review.setContent(content);
        claimReviewRepository.saveAndFlush(review);
    }

    private AppUser newUser(String studentNo, String nickname, String role, String hash, String phone) {
        AppUser user = new AppUser();
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        user.setPasswordHash(hash);
        user.setRole(role);
        user.setStatus("ACTIVE");
        user.setPhone(phone);
        user.setVerifiedAt(LocalDateTime.now());
        return user;
    }

    private Item newItem(Long categoryId, Long locationId) {
        Item item = new Item();
        item.setPublisherId(publisher.getId());
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle("图书馆一楼捡到的校园卡");
        item.setDescription("卡面有姓名缩写");
        item.setEventTime(LocalDateTime.now().minusDays(5));
        item.setContactName("发布者甲");
        item.setContactPhone("13900000001");
        item.setStatus("RETURNED");
        item.setPublishedAt(LocalDateTime.now().minusDays(5));
        return item;
    }
}
