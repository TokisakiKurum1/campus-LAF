package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 图片与失物信息的关联：列表缩略图（第一张）与详情大图都取自同一批 attachment 行。
 *
 * <p>连真库的原因：图片是 attachment 表的多行数据，顺序、覆盖式更新、级联清理都要真 SQL 才能证明。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemImageIntegrationTest {

    private static final String IMAGE_A = "/uploads/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.png";
    private static final String IMAGE_B = "/uploads/bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb.jpg";
    private static final String IMAGE_C = "/uploads/cccccccccccccccccccccccccccccccc.webp";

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

    private AppUser student;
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
        student = appUserRepository.saveAndFlush(newUser("9000501", "图片测试学生", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000502", "图片测试管理员", "ADMIN", hash));
    }

    @Test
    @DisplayName("1. 发布带 2 张图 → 200，images 按提交顺序返回，attachment 落 2 行")
    void createWithImages() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(IMAGE_A, IMAGE_B)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.images", hasSize(2)))
                .andExpect(jsonPath("$.data.images[0]").value(IMAGE_A))
                .andExpect(jsonPath("$.data.images[1]").value(IMAGE_B));

        assertThat(attachmentRepository.count()).isEqualTo(2);
        Long itemId = itemRepository.findAll().getFirst().getId();
        assertThat(attachmentRepository.findByOwnerTypeAndOwnerIdOrderBySortOrderAscIdAsc("ITEM", itemId))
                .extracting(attachment -> attachment.getUrl())
                .containsExactly(IMAGE_A, IMAGE_B);
    }

    @Test
    @DisplayName("2. 列表与详情：匿名访问也能拿到图片，电话仍脱敏")
    void publicListAndDetailExposeImages() throws Exception {
        Long itemId = createAndApprove();

        mockMvc.perform(get("/api/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(itemId))
                .andExpect(jsonPath("$.data.content[0].images[0]").value(IMAGE_A))
                .andExpect(jsonPath("$.data.content[0].contactPhone").value("138****0501"));

        mockMvc.perform(get("/api/items/" + itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images", hasSize(2)))
                .andExpect(jsonPath("$.data.images[1]").value(IMAGE_B));
    }

    @Test
    @DisplayName("3. 修改时传新图 → 覆盖旧图（不是追加），顺序按新提交")
    void updateReplacesImages() throws Exception {
        Long itemId = createItem(IMAGE_A, IMAGE_B);

        mockMvc.perform(put("/api/items/" + itemId)
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(IMAGE_C)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images", hasSize(1)))
                .andExpect(jsonPath("$.data.images[0]").value(IMAGE_C));

        assertThat(attachmentRepository.findByOwnerTypeAndOwnerIdOrderBySortOrderAscIdAsc("ITEM", itemId))
                .hasSize(1);
    }

    @Test
    @DisplayName("4. 修改时不传 images（null）→ 保留原图")
    void updateWithoutImagesKeepsThem() throws Exception {
        Long itemId = createItem(IMAGE_A);

        mockMvc.perform(put("/api/items/" + itemId)
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images", hasSize(1)))
                .andExpect(jsonPath("$.data.images[0]").value(IMAGE_A));
    }

    @Test
    @DisplayName("5. 传外部图片地址 → 400/40001，防止把任意外链写进库")
    void externalImageUrlRejected() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://evil.example.com/a.png")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(containsString("图片地址不合法")));

        assertThat(itemRepository.count()).isZero();
    }

    @Test
    @DisplayName("6. 超过 9 张 → 400/40001")
    void tooManyImagesRejected() throws Exception {
        String[] ten = new String[10];
        for (int i = 0; i < ten.length; i++) {
            ten[i] = "/uploads/" + ("d" + i).repeat(16) + ".png";
        }

        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(ten)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(containsString("最多上传 9 张图片")));
    }

    @Test
    @DisplayName("7. 别人的发布不返回图片也不脱敏失败：公开详情仍是他人视角")
    void detailOfOtherPublisherStillMasked() throws Exception {
        Long itemId = createAndApprove();

        mockMvc.perform(get("/api/items/" + itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactPhone").value("138****0501"))
                .andExpect(jsonPath("$.data.images", hasSize(2)));
    }

    // ---------- 辅助方法 ----------

    private Long createItem(String... images) throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(images)))
                .andExpect(status().isOk());
        return itemRepository.findAll().getFirst().getId();
    }

    /** 发布 + 管理员审核通过，让它进入公开列表。 */
    private Long createAndApprove() throws Exception {
        Long itemId = createItem(IMAGE_A, IMAGE_B);
        mockMvc.perform(post("/api/admin/reviews/" + itemId + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
        return itemId;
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

    private String body(String... images) {
        return """
                {
                  "type": "FOUND",
                  "categoryId": %d,
                  "locationId": %d,
                  "title": "捡到一个水杯",
                  "description": "图书馆一楼自习桌上捡到，杯身贴着蓝色贴纸",
                  "eventTime": "2026-11-30T09:00:00",
                  "contactName": "图片测试学生",
                  "contactPhone": "13800000501",
                  "images": [%s]
                }
                """.formatted(categoryId, locationId, quoted(images));
    }

    private String updateBody(String image) {
        return """
                {
                  "title": "捡到一个水杯",
                  "description": "图书馆一楼自习桌上捡到，杯身贴着蓝色贴纸",
                  "categoryId": %d,
                  "locationId": %d,
                  "eventTime": "2026-11-30T09:00:00",
                  "contactName": "图片测试学生",
                  "contactPhone": "13800000501"%s
                }
                """.formatted(categoryId, locationId,
                image == null ? "" : ",\n  \"images\": [" + quote(image) + "]");
    }

    private String quoted(String... images) {
        return String.join(",", java.util.Arrays.stream(images).map(this::quote).toList());
    }

    private String quote(String image) {
        return "\"" + image + "\"";
    }

    @SuppressWarnings("unused")
    private List<String> images() {
        return List.of(IMAGE_A, IMAGE_B);
    }
}
