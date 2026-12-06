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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 普通请求体上限 100KB；图片上传接口（multipart）不受此限，仍走 2MB 业务校验。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RequestBodySizeLimitIntegrationTest {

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

    private String jsonOfSize(int bytes) {
        String head = "{\"studentNo\":\"";
        String tail = "\",\"password\":\"Abcd1234\"}";
        int fill = bytes - head.length() - tail.length();
        return head + "1".repeat(Math.max(fill, 1)) + tail;
    }

    @Test
    @DisplayName("超过 100KB 的 JSON 请求体被拒绝，返回 413/41301")
    void rejectsJsonBodyOverLimit() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonOfSize(120 * 1024)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value(41301));
    }

    @Test
    @DisplayName("100KB 以内的 JSON 请求体正常进入业务逻辑")
    void allowsJsonBodyUnderLimit() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentNo":"2024001","password":"WrongPass1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40104));
    }

    @Test
    @DisplayName("multipart 上传不触发 100KB 限制")
    void multipartUploadIsNotBlockedByJsonLimit() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/uploads/image")
                        .file(new org.springframework.mock.web.MockMultipartFile(
                                "file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "hello".getBytes())))
                .andExpect(status().isUnauthorized());
    }
}
