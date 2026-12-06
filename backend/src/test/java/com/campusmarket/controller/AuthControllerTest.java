package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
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
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认证接口测试：走完整过滤器链与 JSON 序列化，仓储用 mock 替代，
 * 因此不需要 MySQL；重点验证状态码、错误码、响应体字段与"密码哈希不外泄"。
 */
@SpringBootTest(properties = "app.jwt.secret=integration-test-secret-key-at-least-32-bytes!!")
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppUserRepository appUserRepository;
@MockitoBean
    private MessageRepository messageRepository;
    @MockitoBean
    private HelpContentRepository helpContentRepository;

    @MockitoBean
    private AttachmentRepository attachmentRepository;

    /** local profile 不加载 JPA，失物信息服务依赖的仓储同样需要 mock。 */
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

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    private AppUser activeUser() {
        AppUser user = new AppUser();
        user.setId(1L);
        user.setStudentNo("2024001");
        user.setNickname("测试学生01");
        user.setPasswordHash(passwordEncoder.encode("abc12345"));
        user.setRole("STUDENT");
        user.setStatus("ACTIVE");
        user.setCreatedAt(LocalDateTime.now());
        return user;
    }

    @Test
    @DisplayName("POST /api/auth/register 成功：返回学生角色与 28 个权限点，响应里没有 passwordHash")
    void shouldRegister() throws Exception {
        when(appUserRepository.existsByStudentNo("2024002")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser saved = invocation.getArgument(0);
            saved.setId(2L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentNo\":\"2024002\",\"nickname\":\"小红\",\"password\":\"abc12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.studentNo").value("2024002"))
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.permissions.length()").value(28))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/auth/register 参数不合法：40001，提示学号必须是 7–12 位数字")
    void shouldRejectInvalidRegister() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentNo\":\"abc\",\"nickname\":\"小红\",\"password\":\"abc12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("7–12")));
    }

    @Test
    @DisplayName("登录后带令牌访问 /api/auth/me 能取回本人信息")
    void shouldLoginThenReadMe() throws Exception {
        when(appUserRepository.findByStudentNo("2024001")).thenReturn(Optional.of(activeUser()));
        when(appUserRepository.findById(1L)).thenReturn(Optional.of(activeUser()));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentNo\":\"2024001\",\"password\":\"abc12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(7200))
                .andExpect(jsonPath("$.data.user.nickname").value("测试学生01"))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.data.token");

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.studentNo").value("2024001"))
                .andExpect(jsonPath("$.data.permissions.length()").value(28));
    }

    @Test
    @DisplayName("未带令牌访问 /api/auth/me：401 + 40101")
    void shouldRejectMeWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("登录密码错误：401 + 40104，文案只说'学号或密码错误'")
    void shouldRejectWrongPassword() throws Exception {
        when(appUserRepository.findByStudentNo("2024001")).thenReturn(Optional.of(activeUser()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentNo\":\"2024001\",\"password\":\"wrong12345\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40104))
                .andExpect(jsonPath("$.message").value("学号或密码错误"));
    }
}
