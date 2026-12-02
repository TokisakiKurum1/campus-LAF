package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AppUserRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端待审队列与审核动作的权限边界。
 *
 * <p>重点不是"审核能不能通过"（已有 ItemReviewIntegrationTest 覆盖），
 * 而是：队列只吐待审数据、学生看不到队列、驳回/下架的越权路径也被拦住。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminReviewQueueIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser admin;
    private AppUser student;

    private Item pendingA;
    private Item pendingB;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Long categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        Long locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        String hash = passwordEncoder.encode("Test@1234");
        admin = appUserRepository.saveAndFlush(newUser("9700001", "审核员", "ADMIN", hash));
        student = appUserRepository.saveAndFlush(newUser("9700002", "发布者", "STUDENT", hash));

        pendingA = itemRepository.saveAndFlush(newItem(student.getId(), categoryId, locationId, "PENDING_REVIEW"));
        pendingB = itemRepository.saveAndFlush(newItem(student.getId(), categoryId, locationId, "PENDING_REVIEW"));
        itemRepository.saveAndFlush(newItem(student.getId(), categoryId, locationId, "PUBLISHED"));
    }

    @Test
    @DisplayName("1. 正常：管理员看待审队列 → 200，只有待审核的两条")
    void adminSeesPendingQueue() throws Exception {
        mockMvc.perform(get("/api/admin/reviews")
                        .header("Authorization", bearer(admin))
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.content[1].status").value("PENDING_REVIEW"));
    }

    @Test
    @DisplayName("2. 无权限：学生看待审队列 → 403/40301")
    void studentCannotSeePendingQueue() throws Exception {
        mockMvc.perform(get("/api/admin/reviews")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("3. 未登录：匿名看待审队列 → 401/40101")
    void anonymousCannotSeePendingQueue() throws Exception {
        mockMvc.perform(get("/api/admin/reviews"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("4. 无权限：学生驳回他人的信息 → 403/40301，信息仍待审核")
    void studentCannotReject() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + pendingA.getId() + "/reject")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"我说了算\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        org.assertj.core.api.Assertions
                .assertThat(itemRepository.findById(pendingA.getId()).orElseThrow().getStatus())
                .isEqualTo("PENDING_REVIEW");
    }

    @Test
    @DisplayName("5. 无权限：学生下架他人的信息 → 403/40301")
    void studentCannotTakedown() throws Exception {
        mockMvc.perform(post("/api/admin/items/" + pendingB.getId() + "/takedown")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"我说了算\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("6. 资源不存在：审核不存在的信息 → 404/40401")
    void approveUnknownItemReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/99999999/approve")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    // ---------- 辅助方法 ----------

    private Item newItem(Long publisherId, Long categoryId, Long locationId, String status) {
        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle("图书馆一楼捡到的校园卡");
        item.setDescription("卡面有姓名缩写，已交到服务台");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("发布者");
        item.setContactPhone("13900000001");
        item.setStatus(status);
        if ("PUBLISHED".equals(status)) {
            item.setPublishedAt(LocalDateTime.now().minusDays(1));
        }
        return item;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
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
}
