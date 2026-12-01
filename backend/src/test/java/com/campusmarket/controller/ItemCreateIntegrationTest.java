package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Location;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 按 skills/api-testing 的模板，为 POST /api/items 补齐 4 类硬性用例。
 *
 * <p>为什么连真库：发布要落 item 行、写 CHECK 约束与默认状态，只有真 SQL 才能证明；
 * 纯参数校验与权限注解本可在 mock 档跑，这里合并到一个真库类，减少重复装配。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemCreateIntegrationTest {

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

    private AppUser student;
    private AppUser admin;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        // 自愈：上一次异常的运行可能留下同号账号，先按外键顺序清掉，事务结束会回滚
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Category category = categoryRepository.findByCode("CARD")
                .orElseThrow(() -> new IllegalStateException("测试库缺少分类字典，请先执行 Flyway"));
        Location location = locationRepository.findByCode("LIBRARY_1F")
                .orElseThrow(() -> new IllegalStateException("测试库缺少地点字典，请先执行 Flyway"));
        categoryId = category.getId();
        locationId = location.getId();

        String hash = passwordEncoder.encode("Test@1234");
        student = appUserRepository.saveAndFlush(newUser("9000101", "测试学生", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000102", "测试管理员", "ADMIN", hash));
    }

    @Test
    @DisplayName("1. 正常：学生发布失物信息 → 200/0，落库为待审核")
    void studentCanCreateItem() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.publisherId").value(student.getId()));

        assertThat(itemRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("2. 参数错误：手机号格式非法 → 400/40001，且不落库")
    void invalidPhoneIsRejected() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody().replace("13800000001", "12345")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(containsString("contactPhone")));

        assertThat(itemRepository.count()).isZero();
    }

    @Test
    @DisplayName("3. 未登录：不带令牌发布 → 401/40101")
    void anonymousCannotCreateItem() throws Exception {
        mockMvc.perform(post("/api/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("4. 无权限：管理员发布（无 item:create） → 403/40301")
    void adminCannotCreateItem() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        assertThat(itemRepository.count()).isZero();
    }

    // ---------- 辅助方法 ----------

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

    private String validBody() {
        return """
                {
                  "type": "LOST",
                  "categoryId": %d,
                  "locationId": %d,
                  "title": "丢失一把黑色雨伞",
                  "description": "昨天下午在图书馆一楼自习区丢失，伞柄有白色贴纸",
                  "eventTime": "2026-11-30T09:00:00",
                  "contactName": "测试学生",
                  "contactPhone": "13800000001"
                }
                """.formatted(categoryId, locationId);
    }
}
