package com.campusmarket.controller;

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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SPA 托管测试：前端路由刷新不能 404，同时 API 语义不能被静态页面吞掉。
 *
 * <p>测试用 {@code src/test/resources/static/index.html} 占位，避免依赖
 * {@code npm run build} 的产物（该目录不入库）。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class SpaForwardingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    /** local profile 不加载 JPA，Service 依赖的仓储需要 mock 才能装配上下文。 */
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

    @Test
    @DisplayName("刷新 /login 时内部转发到 /index.html，而不是 404")
    void refreshLoginForwardsToIndexHtml() throws Exception {
        // MockMvc 只记录转发目标、不真正执行转发，因此断言 forwardedUrl；
        // 真实容器里的页面内容由运行时冒烟验证。
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    @DisplayName("刷新 /my/items、/admin/reviews 等前端路由同样转发到 /index.html")
    void refreshNestedRoutesForwardsToIndexHtml() throws Exception {
        for (String path : new String[]{"/", "/my/items", "/my/claims", "/admin/reviews", "/403"}) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(forwardedUrl("/index.html"));
        }
    }

    @Test
    @DisplayName("静态资源 /assets/** 正常托管，且带 nosniff 安全头")
    void servesStaticAssets() throws Exception {
        mockMvc.perform(get("/assets/app.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    @DisplayName("未知 API 路径不会被 SPA 回退吞成 200 的 HTML：未登录仍是 401 JSON")
    void unknownApiPathIsNotSwallowedBySpa() throws Exception {
        mockMvc.perform(get("/api/not-exists"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("CSP 允许同源资源（SPA 需要加载自己的 js/css）")
    void cspAllowsSelfHostedAssets() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(header().string("Content-Security-Policy",
                        containsString("default-src 'self'")))
                .andExpect(header().string("Content-Security-Policy",
                        containsString("frame-ancestors 'none'")));
    }
}
