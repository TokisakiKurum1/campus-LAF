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

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.isOneOf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 失物信息浏览接口：列表过滤、排序白名单、详情脱敏与不可见状态。
 *
 * <p>这些断言都依赖真实 SQL（status 过滤、like、分页排序），mock 仓储等于在测自己的 mock。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemQueryIntegrationTest {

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
    private Long cardCategoryId;
    private Long electronicsCategoryId;
    private Long locationId;
    private Item publishedCard;
    private Item publishedElectronics;
    private Item claimingCard;
    private Item pendingItem;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Category card = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Category electronics = categoryRepository.findByCode("ELECTRONICS")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典"));
        cardCategoryId = card.getId();
        electronicsCategoryId = electronics.getId();
        locationId = location.getId();

        publisher = appUserRepository.saveAndFlush(newUser());

        publishedCard = itemRepository.saveAndFlush(newItem("图书馆捡到的校园卡", cardCategoryId,
                "PUBLISHED", LocalDateTime.now().minusHours(2), "13800001111"));
        publishedElectronics = itemRepository.saveAndFlush(newItem("操场捡到的蓝牙耳机", electronicsCategoryId,
                "PUBLISHED", LocalDateTime.now().minusHours(1), "13700002222"));
        claimingCard = itemRepository.saveAndFlush(newItem("食堂捡到的身份证", cardCategoryId,
                "CLAIMING", LocalDateTime.now().minusMinutes(30), "13600003333"));
        pendingItem = itemRepository.saveAndFlush(newItem("待审核的雨伞", cardCategoryId,
                "PENDING_REVIEW", null, "13500004444"));
    }

    @Test
    @DisplayName("1. 公开列表：只返回已公开/认领中，待审核不出现")
    void listReturnsOnlyPublicItems() throws Exception {
        mockMvc.perform(get("/api/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].status",
                        everyItem(isOneOf("PUBLISHED", "CLAIMING"))));
    }

    @Test
    @DisplayName("2. 分类筛选：只返回该分类的公开信息")
    void listFiltersByCategory() throws Exception {
        mockMvc.perform(get("/api/items").param("categoryId", String.valueOf(cardCategoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[*].categoryId",
                        everyItem(is(cardCategoryId.intValue()))));
    }

    @Test
    @DisplayName("3. 关键词搜索：命中标题/描述，未命中的不返回")
    void listSearchesByKeyword() throws Exception {
        mockMvc.perform(get("/api/items").param("keyword", "耳机"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("操场捡到的蓝牙耳机"));
    }

    @Test
    @DisplayName("4. 排序白名单：暂不支持的排序返回 400/40001")
    void unsupportedSortIsRejected() throws Exception {
        mockMvc.perform(get("/api/items").param("sort", "price_asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("5. 详情脱敏：已公开信息可看，手机号中间四位被隐藏")
    void detailIsMasked() throws Exception {
        mockMvc.perform(get("/api/items/" + publishedCard.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.contactPhone").value("138****1111"));
    }

    @Test
    @DisplayName("6. 未公开的信息详情按不存在处理：404/40401")
    void pendingDetailIsHidden() throws Exception {
        mockMvc.perform(get("/api/items/" + pendingItem.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    // ---------- 辅助方法 ----------

    private AppUser newUser() {
        AppUser user = new AppUser();
        user.setStudentNo("9000301");
        user.setNickname("浏览测试发布者");
        user.setPasswordHash(passwordEncoder.encode("Test@1234"));
        user.setRole("STUDENT");
        user.setStatus("ACTIVE");
        user.setVerifiedAt(LocalDateTime.now());
        return user;
    }

    private Item newItem(String title, Long categoryId, String status,
                         LocalDateTime publishedAt, String phone) {
        Item item = new Item();
        item.setPublisherId(publisher.getId());
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle(title);
        item.setDescription(title + "，测试数据");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("发布者");
        item.setContactPhone(phone);
        item.setStatus(status);
        item.setPublishedAt(publishedAt);
        return item;
    }
}
