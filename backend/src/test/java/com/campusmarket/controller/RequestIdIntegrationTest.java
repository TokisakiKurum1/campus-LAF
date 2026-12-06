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
import com.campusmarket.security.RequestIdFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 请求链路标识：每个响应都要带 {@code X-Request-Id}，且两名请求的值不能重复。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RequestIdIntegrationTest {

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

    @Test
    @DisplayName("成功响应带 X-Request-Id，且两次请求的值不同")
    void responsesCarryDistinctRequestIds() throws Exception {
        MvcResult first = mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().exists(RequestIdFilter.REQUEST_ID_HEADER))
                .andReturn();
        MvcResult second = mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andReturn();

        String firstId = first.getResponse().getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        String secondId = second.getResponse().getHeader(RequestIdFilter.REQUEST_ID_HEADER);

        // UUID 去掉连字符后是 32 位十六进制
        assertThat(firstId).matches("[0-9a-f]{32}");
        assertThat(secondId).matches("[0-9a-f]{32}");
        assertThat(firstId).isNotEqualTo(secondId);
    }

    @Test
    @DisplayName("拒绝类响应同样带 X-Request-Id，便于按 id 检索日志")
    void rejectedResponsesAlsoCarryRequestId() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(RequestIdFilter.REQUEST_ID_HEADER));
    }

    @Test
    @DisplayName("不采信客户端传入的 X-Request-Id，始终由服务端生成")
    void ignoresClientSuppliedRequestId() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/health")
                        .header(RequestIdFilter.REQUEST_ID_HEADER, "client-forged-id"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getHeader(RequestIdFilter.REQUEST_ID_HEADER))
                .isNotEqualTo("client-forged-id")
                .matches("[0-9a-f]{32}");
    }
}
