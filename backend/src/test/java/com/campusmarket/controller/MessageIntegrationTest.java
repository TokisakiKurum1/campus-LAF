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
import com.campusmarket.repository.MessageRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 站内消息：认领单状态变化时给相关人各发一条，且只能读自己的。
 *
 * <p>连真库的原因：消息的收件人、类型、未读数都来自真实事务里的写入，
 * 用 mock 只能证明"调用了 notify"，证明不了到底发给了谁。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MessageIntegrationTest {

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
    private MessageRepository messageRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private LocationRepository locationRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;

    private AppUser publisher;
    private AppUser claimant;
    private AppUser other;
    private AppUser admin;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        messageRepository.deleteAll();
        attachmentRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        auditLogRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD").orElseThrow();
        Location location = locationRepository.findByCode("LIBRARY_1F").orElseThrow();
        categoryId = category.getId();
        locationId = location.getId();

        String hash = passwordEncoder.encode("Test@1234");
        publisher = appUserRepository.saveAndFlush(newUser("9001201", "消息发布者", "STUDENT", hash));
        claimant = appUserRepository.saveAndFlush(newUser("9001202", "消息申请人", "STUDENT", hash));
        other = appUserRepository.saveAndFlush(newUser("9001203", "消息路人", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9001204", "消息管理员", "ADMIN", hash));
    }

    @Test
    @DisplayName("1. 发布者接受认领 → 申请人收到 CLAIM_ACCEPTED 消息")
    void claimantReceivesAcceptedMessage() throws Exception {
        Long itemId = createAndApprove();
        Long claimId = apply(itemId, claimant);

        mockMvc.perform(post("/api/claims/" + claimId + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk());

        assertThat(messageRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(
                claimant.getId(), org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                .extracting(m -> m.getType())
                .containsExactly("CLAIM_ACCEPTED");
    }

    @Test
    @DisplayName("2. 发布者拒绝认领 → 申请人收到 CLAIM_REJECTED 且带原因")
    void claimantReceivesRejectedMessage() throws Exception {
        Long itemId = createAndApprove();
        Long claimId = apply(itemId, claimant);

        mockMvc.perform(post("/api/claims/" + claimId + "/reject")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"特征描述与实物不符\"}"))
                .andExpect(status().isOk());

        var messages = messageRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(
                claimant.getId(), org.springframework.data.domain.PageRequest.of(0, 10)).getContent();
        assertThat(messages).hasSize(1);
        assertThat(messages.getFirst().getType()).isEqualTo("CLAIM_REJECTED");
        assertThat(messages.getFirst().getBody()).contains("特征描述与实物不符");
    }

    @Test
    @DisplayName("3. 我的消息列表只包含自己的消息")
    void listOnlyOwnMessages() throws Exception {
        Long itemId = createAndApprove();
        Long claimId = apply(itemId, claimant);
        mockMvc.perform(post("/api/claims/" + claimId + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/messages").header("Authorization", bearer(claimant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].type").value("CLAIM_ACCEPTED"));

        mockMvc.perform(get("/api/messages").header("Authorization", bearer(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    @DisplayName("4. 未读数与单条已读：读后未读数归零")
    void unreadCountAndMarkRead() throws Exception {
        Long itemId = createAndApprove();
        Long claimId = apply(itemId, claimant);
        mockMvc.perform(post("/api/claims/" + claimId + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/messages/unread-count").header("Authorization", bearer(claimant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(1));

        Long messageId = messageRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(
                claimant.getId(), org.springframework.data.domain.PageRequest.of(0, 1))
                .getContent().getFirst().getId();
        mockMvc.perform(post("/api/messages/" + messageId + "/read")
                        .header("Authorization", bearer(claimant)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/messages/unread-count").header("Authorization", bearer(claimant)))
                .andExpect(jsonPath("$.data").value(0));
    }

    @Test
    @DisplayName("5. 全部标为已读 → 未读数归零")
    void markAllRead() throws Exception {
        Long itemId = createAndApprove();
        Long claimId = apply(itemId, claimant);
        mockMvc.perform(post("/api/claims/" + claimId + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/messages/read-all").header("Authorization", bearer(claimant)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/messages/unread-count").header("Authorization", bearer(claimant)))
                .andExpect(jsonPath("$.data").value(0));
    }

    @Test
    @DisplayName("6. 读别人的消息 → 404/40401")
    void cannotReadOthersMessage() throws Exception {
        Long itemId = createAndApprove();
        Long claimId = apply(itemId, claimant);
        mockMvc.perform(post("/api/claims/" + claimId + "/accept")
                        .header("Authorization", bearer(publisher)))
                .andExpect(status().isOk());

        Long messageId = messageRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(
                claimant.getId(), org.springframework.data.domain.PageRequest.of(0, 1))
                .getContent().getFirst().getId();

        mockMvc.perform(post("/api/messages/" + messageId + "/read")
                        .header("Authorization", bearer(other)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    @DisplayName("7. 匿名读消息 → 401/40101")
    void anonymousRejected() throws Exception {
        mockMvc.perform(get("/api/messages"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    private Long createAndApprove() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(publisher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "FOUND",
                                  "categoryId": %d,
                                  "locationId": %d,
                                  "title": "捡到一个卡包",
                                  "description": "图书馆一楼服务台捡到",
                                  "eventTime": "2026-11-20T10:00:00",
                                  "contactName": "消息发布者",
                                  "contactPhone": "13800001201"
                                }
                                """.formatted(categoryId, locationId)))
                .andExpect(status().isOk());
        Item item = itemRepository.findAll().getFirst();
        mockMvc.perform(post("/api/admin/reviews/" + item.getId() + "/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
        return item.getId();
    }

    private Long apply(Long itemId, AppUser user) throws Exception {
        mockMvc.perform(post("/api/items/" + itemId + "/claims")
                        .header("Authorization", bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"featureDesc\":\"卡包里有蓝色门禁卡\"}"))
                .andExpect(status().isOk());
        return claimRepository.findAll().getFirst().getId();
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
