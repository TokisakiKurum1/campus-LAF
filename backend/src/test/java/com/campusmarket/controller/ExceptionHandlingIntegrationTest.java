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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 未处理异常的统一出口：500 + {@code {code: 50001, message: "服务器内部错误"}}，
 * 响应体里不得出现异常类名、SQL、堆栈或内部路径。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ExceptionHandlingIntegrationTest.FaultConfig.class)
class ExceptionHandlingIntegrationTest {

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
    @MockitoBean
    private ItemRepository itemRepository;
    @MockitoBean
    private CategoryRepository categoryRepository;
    @MockitoBean
    private LocationRepository locationRepository;
    @MockitoBean
    private ClaimRepository claimRepository;
    @MockitoBean
    private AuditLogRepository auditLogRepository;
    @MockitoBean
    private HandoverRepository handoverRepository;
    @MockitoBean
    private HandoverRevisionRepository handoverRevisionRepository;
    @MockitoBean
    private ClaimReviewRepository claimReviewRepository;

    @MockitoBean
    private AiMatchRepository aiMatchRepository;

    @TestConfiguration
    static class FaultConfig {
        @Bean
        FaultController faultController() {
            return new FaultController();
        }
    }

    /** 只在测试上下文里存在的故障端点，用来验证兜底处理器。 */
    @RestController
    static class FaultController {
        @GetMapping("/api/test/fault")
        Object fault() {
            throw new IllegalStateException("内部细节：jdbc:mysql://secret-host/campus_laf");
        }
    }

    @Test
    @DisplayName("未处理异常返回 50001 与通用文案，且不泄露内部细节")
    void unexpectedExceptionIsMasked() throws Exception {
        mockMvc.perform(get("/api/test/fault")
                        .with(user("tester").authorities(new SimpleGrantedAuthority("item:create"))))
                .andExpect(status().isInternalServerError())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value(50001))
                .andExpect(jsonPath("$.message").value("服务器内部错误"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("jdbc:mysql"))))
                .andExpect(content().string(not(containsString("at com.campusmarket"))))
                .andExpect(content().string(not(containsString("\tat "))));
    }
}
