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

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 公开列表的多条件检索：类型、地点、日期区间、排序。
 *
 * <p>连真库的原因：筛选条件最终落到 JPQL 的 nullable 参数与 function('date') 上，
 * 只有真 MySQL 能证明"条件不传就不参与过滤"。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemSearchFilterIntegrationTest {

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

    private AppUser publisher;
    private AppUser admin;
    private Long cardCategoryId;
    private Long keyCategoryId;
    private Long libraryId;
    private Long canteenId;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        Category card = categoryRepository.findByCode("CARD").orElseThrow();
        Category key = categoryRepository.findByCode("KEY").orElseThrow();
        Location library = locationRepository.findByCode("LIBRARY_1F").orElseThrow();
        Location canteen = locationRepository.findByCode("CANTEEN_1").orElseThrow();
        cardCategoryId = card.getId();
        keyCategoryId = key.getId();
        libraryId = library.getId();
        canteenId = canteen.getId();

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9000901", "检索发布者", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000902", "检索管理员", "ADMIN", hash));
    }

    @Test
    @DisplayName("1. 按类型筛选：只返回寻物启事")
    void filterByType() throws Exception {
        publish("LOST", cardCategoryId, libraryId, "丢失校园卡", "2026-11-20T10:00:00");
        publish("FOUND", cardCategoryId, libraryId, "捡到钥匙串", "2026-11-21T10:00:00");

        mockMvc.perform(get("/api/items").param("type", "LOST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("丢失校园卡"));
    }

    @Test
    @DisplayName("2. 按地点筛选：只返回食堂")
    void filterByLocation() throws Exception {
        publish("FOUND", cardCategoryId, libraryId, "图书馆捡到水杯", "2026-11-20T10:00:00");
        publish("FOUND", cardCategoryId, canteenId, "食堂捡到饭卡", "2026-11-21T10:00:00");

        mockMvc.perform(get("/api/items").param("locationId", String.valueOf(canteenId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("食堂捡到饭卡"));
    }

    @Test
    @DisplayName("3. 日期区间筛选：只返回 11-21 当天的记录")
    void filterByDateRange() throws Exception {
        publish("FOUND", cardCategoryId, libraryId, "早一些的记录", "2026-11-20T10:00:00");
        publish("FOUND", cardCategoryId, libraryId, "晚一些的记录", "2026-11-21T10:00:00");

        mockMvc.perform(get("/api/items")
                        .param("dateFrom", "2026-11-21")
                        .param("dateTo", "2026-11-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("晚一些的记录"));
    }

    @Test
    @DisplayName("4. 排序 oldest：最早发布的排在前面")
    void sortOldestFirst() throws Exception {
        publish("FOUND", cardCategoryId, libraryId, "先发布的", "2026-11-20T10:00:00");
        publish("FOUND", cardCategoryId, libraryId, "后发布的", "2026-11-22T10:00:00");

        mockMvc.perform(get("/api/items").param("sort", "oldest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("先发布的"));
    }

    @Test
    @DisplayName("5. 分类 + 关键词组合：两个条件同时生效")
    void filterByCategoryAndKeyword() throws Exception {
        publish("FOUND", keyCategoryId, libraryId, "捡到一串钥匙", "2026-11-20T10:00:00");
        publish("FOUND", cardCategoryId, libraryId, "捡到校园卡", "2026-11-21T10:00:00");

        mockMvc.perform(get("/api/items")
                        .param("categoryId", String.valueOf(keyCategoryId))
                        .param("keyword", "钥匙"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[*].title", everyItem(is("捡到一串钥匙"))));
    }

    @Test
    @DisplayName("6. 不传条件时只返回已公开的信息：待审核的不出现")
    void defaultOnlyPublic() throws Exception {
        publishPending("FOUND", cardCategoryId, libraryId, "待审核的", "2026-11-21T10:00:00");

        mockMvc.perform(get("/api/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    /** 发布一条信息但不审核，停留在待审核。 */
    private void publishPending(String type, Long categoryId, Long locationId, String title,
                                String eventTime) throws Exception {
        postItem(type, categoryId, locationId, title, eventTime);
    }

    /** 发布一条信息并立即审核通过，使其进入公开列表。 */
    private void publish(String type, Long categoryId, Long locationId, String title,
                         String eventTime) throws Exception {
        postItem(type, categoryId, locationId, title, eventTime);
        Item item = itemRepository.findAll().stream()
                .filter(i -> i.getTitle().equals(title)).findFirst().orElseThrow();
        mockMvc.perform(post("/api/admin/reviews/" + item.getId() + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
    }

    private void postItem(String type, Long categoryId, Long locationId, String title,
                          String eventTime) throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "%s",
                                  "categoryId": %d,
                                  "locationId": %d,
                                  "title": "%s",
                                  "description": "用于筛选测试的描述",
                                  "eventTime": "%s",
                                  "contactName": "检索发布者",
                                  "contactPhone": "13800000901"
                                }
                                """.formatted(type, categoryId, locationId, title, eventTime)))
                .andExpect(status().isOk());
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
