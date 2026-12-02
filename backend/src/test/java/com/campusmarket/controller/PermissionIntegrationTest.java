package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 越权访问集成测试：真实装配 Spring Security 过滤器链 + 方法级权限 + Service 归属校验，
 * 连测试库 campus_laf_test，逐条断言 HTTP 状态码与业务错误码。
 *
 * <p>错误码用本项目五位体系：
 * 未登录 40101、令牌过期 40102、令牌无效 40103、接口权限不足 40301、非本人数据 10007。
 * 需求里的 1002 对应 401 系列，1003 对应 40301 / 10007。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PermissionIntegrationTest {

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

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private AppUser studentA;
    private AppUser studentB;
    private AppUser studentC;
    private AppUser admin;
    private Item itemOfB;
    private Claim claimOfB;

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
        studentA = appUserRepository.saveAndFlush(newUser("9000001", "学生甲", "STUDENT", hash));
        studentB = appUserRepository.saveAndFlush(newUser("9000002", "学生乙", "STUDENT", hash));
        studentC = appUserRepository.saveAndFlush(newUser("9000004", "学生丙", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000003", "管理员甲", "ADMIN", hash));

        itemOfB = itemRepository.saveAndFlush(newItem(studentB.getId(), "学生乙捡到的校园卡"));
        claimOfB = new Claim();
        claimOfB.setItemId(itemOfB.getId());
        claimOfB.setClaimantId(studentC.getId());
        claimOfB.setStatus("PENDING");
        claimOfB.setFeatureDesc("卡套是深蓝色");
        claimOfB = claimRepository.saveAndFlush(claimOfB);
    }

    @Test
    @DisplayName("1. 未登录发布失物信息 → 401 + 40101")
    void anonymousCannotCreateItem() throws Exception {
        mockMvc.perform(post("/api/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createItemBody()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("2. 学生调用管理员审核接口 → 403 + 40301")
    void studentCannotApproveItem() throws Exception {
        mockMvc.perform(post("/api/admin/reviews/" + itemOfB.getId() + "/approve")
                        .header("Authorization", bearer(studentA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("3. 学生甲修改学生乙发布的信息 → 403 + 10007")
    void studentCannotUpdateOthersItem() throws Exception {
        mockMvc.perform(put("/api/items/" + itemOfB.getId())
                        .header("Authorization", bearer(studentA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateItemBody()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
    }

    @Test
    @DisplayName("4. 管理员发布失物信息（无 item:create） → 403 + 40301")
    void adminCannotCreateItem() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createItemBody()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("5. 学生修改用户角色（无 admin:create） → 403 + 40301")
    void studentCannotUpdateUserRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/" + studentB.getId() + "/roles")
                        .header("Authorization", bearer(studentA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("6. 伪造令牌 → 401 + 40103；过期令牌 → 401 + 40102")
    void forgedOrExpiredTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer not-a-real-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40103));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40102));
    }

    @Test
    @DisplayName("7. 学生甲查看学生乙的认领单 → 403 + 10007")
    void studentCannotReadOthersClaim() throws Exception {
        mockMvc.perform(get("/api/claims/" + claimOfB.getId())
                        .header("Authorization", bearer(studentA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));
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

    private Item newItem(Long publisherId, String title) {
        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(categoryId);
        item.setLocationId(locationId);
        item.setTitle(title);
        item.setDescription("在图书馆一楼捡到，已交到服务台");
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("同学乙");
        item.setContactPhone("13900000002");
        item.setStatus("PUBLISHED");
        item.setPublishedAt(LocalDateTime.now().minusDays(1));
        return item;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }

    private String expiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(studentA.getId()))
                .claim("studentNo", studentA.getStudentNo())
                .claim("role", studentA.getRole())
                .issuedAt(Date.from(now.minus(4, ChronoUnit.HOURS)))
                .expiration(Date.from(now.minus(2, ChronoUnit.HOURS)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private String createItemBody() {
        return """
                {
                  "type": "FOUND",
                  "categoryId": %d,
                  "locationId": %d,
                  "title": "捡到一把雨伞",
                  "description": "在教学楼 B 座门口捡到",
                  "eventTime": "2026-11-30T09:00:00",
                  "contactName": "学生甲",
                  "contactPhone": "13800000001"
                }
                """.formatted(categoryId, locationId);
    }

    private String updateItemBody() {
        return """
                {
                  "categoryId": %d,
                  "locationId": %d,
                  "title": "被篡改的标题",
                  "description": "想改别人的信息",
                  "eventTime": "2026-11-30T09:00:00",
                  "contactName": "学生甲",
                  "contactPhone": "13800000001"
                }
                """.formatted(categoryId, locationId);
    }
}
