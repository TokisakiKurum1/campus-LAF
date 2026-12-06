package com.campusmarket.controller;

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
import com.campusmarket.repository.HelpContentRepository;
import com.campusmarket.repository.HandoverRepository;
import com.campusmarket.repository.HandoverRevisionRepository;
import com.campusmarket.repository.MessageRepository;
import com.campusmarket.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 接口级权限测试：验证 {@code @PreAuthorize} 与两个异常处理器真正接在过滤器链上。
 *
 * <p>这里不连数据库，仓储用 mock；重点是"没登录 → 401"、"权限不够 → 403"两条链路，
 * 以及有权限时请求能顺利穿过安全层到达 Service。</p>
 */
@SpringBootTest(properties = "app.jwt.secret=integration-test-secret-key-at-least-32-bytes!!")
@AutoConfigureMockMvc
class ItemAuthorizationTest {

    private static final String BODY = """
            {"title":"新标题","description":"新描述","categoryId":1,"locationId":2,
             "eventTime":"2026-11-30T10:00:00","contactName":"李四","contactPhone":"13900002222"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AppUserRepository appUserRepository;
@MockitoBean
    private MessageRepository messageRepository;
    @MockitoBean
    private HelpContentRepository helpContentRepository;

    @MockitoBean
    private AttachmentRepository attachmentRepository;
    @MockitoBean
    private ItemRepository itemRepository;
    @MockitoBean
    private CategoryRepository categoryRepository;
    @MockitoBean
    private LocationRepository locationRepository;
    @MockitoBean
    private ClaimRepository claimRepository;
    @MockitoBean
    private ClaimReviewRepository claimReviewRepository;
    @MockitoBean
    private AuditLogRepository auditLogRepository;
    @MockitoBean
    private HandoverRepository handoverRepository;
    @MockitoBean
    private HandoverRevisionRepository handoverRevisionRepository;

    @MockitoBean
    private AiMatchRepository aiMatchRepository;

    private AppUser user(long id, String studentNo, String role) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setStudentNo(studentNo);
        user.setNickname(studentNo);
        user.setRole(role);
        user.setStatus("ACTIVE");
        return user;
    }

    private String tokenOf(AppUser user) {
        return jwtService.issue(user).token();
    }

    private Item itemOf(long publisherId) {
        Item item = new Item();
        item.setId(11L);
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(1L);
        item.setLocationId(2L);
        item.setTitle("旧标题");
        item.setDescription("旧描述");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("张三");
        item.setContactPhone("13800001111");
        item.setStatus("PUBLISHED");
        item.setCreatedAt(LocalDateTime.now());
        return item;
    }

    @Test
    @DisplayName("未带令牌修改信息：401 + 40101（AuthenticationEntryPoint 生效）")
    void shouldReturn401WhenAnonymous() throws Exception {
        mockMvc.perform(put("/api/items/11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("管理员调用学生接口：403 + 40301（AccessDeniedHandler 生效，方法体根本没执行）")
    void shouldReturn403WhenRoleLacksPermission() throws Exception {
        AppUser admin = user(9L, "admin01", "ADMIN");
        when(appUserRepository.findById(9L)).thenReturn(Optional.of(admin));

        mockMvc.perform(put("/api/items/11")
                        .header("Authorization", "Bearer " + tokenOf(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("学生修改本人信息：放行并返回更新后的内容")
    void shouldAllowOwnerToUpdate() throws Exception {
        AppUser student = user(7L, "2024001", "STUDENT");
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(student));
        when(itemRepository.findById(11L)).thenReturn(Optional.of(itemOf(7L)));
        when(categoryRepository.existsById(1L)).thenReturn(true);
        when(locationRepository.existsById(2L)).thenReturn(true);
        when(itemRepository.saveAndFlush(any(Item.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(put("/api/items/11")
                        .header("Authorization", "Bearer " + tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("新标题"))
                .andExpect(jsonPath("$.data.publisherId").value(7));
    }

    @Test
    @DisplayName("学生修改他人信息：403 + 10007（接口权限通过，数据权限兜底）")
    void shouldRejectOtherPersonsItemAtServiceLayer() throws Exception {
        AppUser student = user(7L, "2024001", "STUDENT");
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(student));
        when(itemRepository.findById(11L)).thenReturn(Optional.of(itemOf(99L)));

        mockMvc.perform(put("/api/items/11")
                        .header("Authorization", "Bearer " + tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007))
                .andExpect(jsonPath("$.message").value("非本人操作"));
    }
}
