package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Claim;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 各接口的边界用例集合：重复注册、伪造令牌、翻页上限、404、匿名写操作、重复接受、非双方确认。
 *
 * <p>这些断言都依赖真实约束或真实数据（唯一索引、分页裁剪、状态机），因此走 test profile 真库；
 * 只有纯参数校验（空学号）在库里没有痕迹，但为了与同类用例放在一起，也在这里跑。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EdgeCasesIntegrationTest {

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
    private AppUser other;
    private AppUser superAdmin;

    private Item publishedItem;
    private Item claimingItem;

    @BeforeEach
    void setUp() {
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Long categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        Long locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        String hash = passwordEncoder.encode("Test@1234");
        student = appUserRepository.saveAndFlush(newUser("9800001", "学生甲", "STUDENT", hash));
        other = appUserRepository.saveAndFlush(newUser("9800002", "学生乙", "STUDENT", hash));
        superAdmin = appUserRepository.saveAndFlush(newUser("9800003", "超管", "SUPER_ADMIN", hash));

        publishedItem = itemRepository.saveAndFlush(newItem(student.getId(), categoryId, locationId, "PUBLISHED"));
        claimingItem = itemRepository.saveAndFlush(newItem(student.getId(), categoryId, locationId, "CLAIMING"));
    }

    @Test
    @DisplayName("1. 重复注册：同一学号再注册一次 → 409/40903")
    void duplicateRegisterIsRejected() throws Exception {
        String body = """
                {"studentNo": "9800001", "nickname": "新同学", "password": "abc12345"}
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40903));
    }

    @Test
    @DisplayName("2. 参数错误：登录时学号为空 → 400/40001")
    void blankStudentNoOnLoginIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentNo\":\"\",\"password\":\"Test@1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("studentNo")));
    }

    @Test
    @DisplayName("3. 伪造令牌：访问 /api/auth/me → 401/40103")
    void forgedTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer not-a-real-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40103));
    }

    @Test
    @DisplayName("4. 资源不存在：查看不存在的失物信息 → 404/40401")
    void unknownItemDetailReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/items/99999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    @DisplayName("5. 翻页上限：pageSize=999 被压到 50")
    void pageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/items").param("pageSize", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.size").value(50));
    }

    @Test
    @DisplayName("6. 资源不存在：超管给不存在的用户改角色 → 404/40401")
    void updateRoleOfUnknownUserReturnsNotFound() throws Exception {
        mockMvc.perform(put("/api/admin/users/99999999/roles")
                        .header("Authorization", bearer(superAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    @DisplayName("7. 未登录：匿名发起认领 → 401/40101")
    void anonymousCannotCreateClaim() throws Exception {
        mockMvc.perform(post("/api/items/" + publishedItem.getId() + "/claims")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"featureDesc\":\"卡套是深蓝色的\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("8. 状态不允许：接受一条已经接受过的申请 → 409/40901")
    void cannotAcceptAlreadyAcceptedClaim() throws Exception {
        Claim claim = claimRepository.saveAndFlush(acceptedClaim(claimingItem.getId(), other.getId()));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/accept")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        assertThat(claimRepository.findById(claim.getId()).orElseThrow().getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("9. 不是双方：路人确认交接 → 403/10007")
    void outsiderCannotConfirm() throws Exception {
        Claim claim = claimRepository.saveAndFlush(acceptedClaim(claimingItem.getId(), other.getId()));
        AppUser outsider = appUserRepository.saveAndFlush(
                newUser("9800004", "路人", "STUDENT", passwordEncoder.encode("Test@1234")));

        mockMvc.perform(post("/api/claims/" + claim.getId() + "/confirm")
                        .header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(10007));

        assertThat(claimRepository.findById(claim.getId()).orElseThrow().getStatus()).isEqualTo("ACCEPTED");
    }

    // ---------- 辅助方法 ----------

    private Claim acceptedClaim(Long itemId, Long claimantId) {
        Claim claim = new Claim();
        claim.setItemId(itemId);
        claim.setClaimantId(claimantId);
        claim.setFeatureDesc("卡套是深蓝色的，背面有一道划痕");
        claim.setStatus("ACCEPTED");
        claim.setAcceptedAt(LocalDateTime.now());
        claim.setExpireAt(LocalDateTime.now().plusHours(48));
        return claim;
    }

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
        item.setPublishedAt(LocalDateTime.now().minusDays(1));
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
