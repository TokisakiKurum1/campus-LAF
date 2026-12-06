package com.campusmarket.controller;

import com.campusmarket.ai.AiClient;
import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AiMatchRepository;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AttachmentRepository;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ClaimReviewRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.repository.MessageRepository;
import com.campusmarket.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AI 接口在"未配置模型"时的降级行为。
 *
 * <p>测试库固定 {@code app.ai.enabled=false}，这里验证的是：</p>
 * <ol>
 *   <li>AI 不可用时接口仍返回 200，而不是 500；</li>
 *   <li>规则层（手机号/学号检测）照常工作；</li>
 *   <li>权限边界与匿名访问仍然生效；</li>
 *   <li>撮合结果对所有角色都返回空列表，不泄露未公开信息。</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private ItemRepository itemRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private LocationRepository locationRepository;
    @Autowired
    private AttachmentRepository attachmentRepository;
    @Autowired
    private ClaimReviewRepository claimReviewRepository;
    @Autowired
    private ClaimRepository claimRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private MessageRepository messageRepository;
    @Autowired
    private AiMatchRepository aiMatchRepository;
    @Autowired
    private AiClient aiClient;

    private AppUser student;
    private AppUser admin;
    private Item pendingItem;
    private Item publicItem;

    @BeforeEach
    void setUp() {
        aiMatchRepository.deleteAll();
        messageRepository.deleteAll();
        claimReviewRepository.deleteAll();
        claimRepository.deleteAll();
        attachmentRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        student = appUserRepository.save(newUser("9400001", "AI 学生", "STUDENT"));
        admin = appUserRepository.save(newUser("9400002", "AI 管理员", "ADMIN"));

        Long categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        Long locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        pendingItem = itemRepository.save(newItem(student.getId(), categoryId, locationId, "PENDING_REVIEW",
                "捡到一张校园卡", "卡面写着姓名，联系电话 13812345678，学号 2024009，请失主联系我"));
        publicItem = itemRepository.save(newItem(student.getId(), categoryId, locationId, "PUBLISHED",
                "丢失一把蓝色雨伞", "今天下午在图书馆一楼丢失，伞柄有贴纸"));
    }

    @Test
    @DisplayName("学生请求分类建议：AI 未启用时返回 available=false，接口不报错")
    void suggestDegradesWhenAiDisabled() throws Exception {
        mockMvc.perform(post("/api/ai/suggest-category")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"LOST","title":"蓝色雨伞","description":"在图书馆一楼丢了，伞柄有贴纸"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.available").value(false))
                .andExpect(jsonPath("$.data.categories").isEmpty())
                .andExpect(jsonPath("$.data.note").value(org.hamcrest.Matchers.containsString("AI")));
    }

    @Test
    @DisplayName("分类建议：标题与描述都为空返回 40001")
    void suggestRejectsBlankText() throws Exception {
        mockMvc.perform(post("/api/ai/suggest-category")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"LOST","title":"","description":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("分类建议：匿名不可调用")
    void suggestRequiresLogin() throws Exception {
        mockMvc.perform(post("/api/ai/suggest-category")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"LOST","title":"雨伞","description":"在图书馆丢了"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("审核预检：规则层命中手机号，AI 不可用也给出风险等级")
    void precheckDetectsPhoneByRule() throws Exception {
        mockMvc.perform(get("/api/admin/reviews/" + pendingItem.getId() + "/ai-check")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.available").value(false))
                .andExpect(jsonPath("$.data.riskLevel").value("MEDIUM"))
                .andExpect(jsonPath("$.data.suggestedAction").value("REVIEW"))
                .andExpect(jsonPath("$.data.ruleHits", org.hamcrest.Matchers.hasItem(
                        org.hamcrest.Matchers.containsString("手机号"))));
    }

    @Test
    @DisplayName("审核预检：学生无权调用")
    void precheckForbiddenForStudent() throws Exception {
        mockMvc.perform(get("/api/admin/reviews/" + pendingItem.getId() + "/ai-check")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("看板简报：AI 关闭时返回规则兜底文案")
    void insightFallsBack() throws Exception {
        mockMvc.perform(get("/api/admin/stats/insight").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false))
                .andExpect(jsonPath("$.data.summary", org.hamcrest.Matchers.containsString("条信息")));
    }

    @Test
    @DisplayName("看板简报：学生无权调用")
    void insightForbiddenForStudent() throws Exception {
        mockMvc.perform(get("/api/admin/stats/insight").header("Authorization", bearer(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("可能相关：匿名可查公开信息，AI 关闭时为空列表")
    void similarIsPublicAndEmpty() throws Exception {
        mockMvc.perform(get("/api/ai/items/" + publicItem.getId() + "/similar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @DisplayName("可能相关：未公开信息不返回任何内容（避免探测）")
    void similarHidesPendingItem() throws Exception {
        mockMvc.perform(get("/api/ai/items/" + pendingItem.getId() + "/similar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @DisplayName("AI 客户端在测试环境应处于不可用状态")
    void aiClientUnavailableInTests() {
        org.assertj.core.api.Assertions.assertThat(aiClient.available()).isFalse();
    }

    private AppUser newUser(String studentNo, String nickname, String role) {
        AppUser user = new AppUser();
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        user.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz0123456789012345678901234567890");
        user.setRole(role);
        user.setStatus("ACTIVE");
        return user;
    }

    private Item newItem(Long publisherId, Long categoryId, Long locationId, String status,
                         String title, String description) {
        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle(title);
        item.setDescription(description);
        item.setEventTime(LocalDateTime.now().minusHours(2));
        item.setContactName("AI 测试");
        item.setContactPhone("13800000000");
        item.setStatus(status);
        item.setPublishedAt("PUBLISHED".equals(status) ? LocalDateTime.now() : null);
        item.setExpireAt("PUBLISHED".equals(status) ? LocalDateTime.now().plusDays(30) : null);
        return item;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }
}
