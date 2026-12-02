package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ClaimReviewRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 「我的发布」「字典」「后台用户列表」「权限矩阵」四个新接口的权限与数据范围。
 *
 * <p>这些接口是给业务页面用的：字典要匿名可读，我的发布只能看自己的，
 * 后台列表只给超管，权限矩阵只读。重点验证 URL 层放行与方法级权限没有互相打架。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PageApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private ClaimReviewRepository claimReviewRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private AppUser studentA;
    private AppUser studentB;
    private AppUser admin;
    private AppUser superAdmin;

    private Item itemA;
    private Item itemB;

    @BeforeEach
    void setUp() {
        claimReviewRepository.deleteAll();
        claimRepository.deleteAll();
        itemRepository.deleteAll();
        appUserRepository.deleteAll();

        Long categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        Long locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();

        String hash = passwordEncoder.encode("Test@1234");
        studentA = appUserRepository.saveAndFlush(newUser("9400001", "甲同学", "STUDENT", hash));
        studentB = appUserRepository.saveAndFlush(newUser("9400002", "乙同学", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9400011", "管理员", "ADMIN", hash));
        superAdmin = appUserRepository.saveAndFlush(newUser("9400012", "超管", "SUPER_ADMIN", hash));

        itemA = itemRepository.saveAndFlush(newItem(studentA.getId(), categoryId, locationId, "PUBLISHED"));
        itemB = itemRepository.saveAndFlush(newItem(studentB.getId(), categoryId, locationId, "PUBLISHED"));
    }

    @Test
    @DisplayName("1. 字典：匿名可取分类与地点 → 200 且非空")
    void dictIsPublic() throws Exception {
        mockMvc.perform(get("/api/dict/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].code").exists());

        mockMvc.perform(get("/api/dict/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].name").exists());
    }

    @Test
    @DisplayName("2. 我的发布：匿名 → 401/40101（不会被公开列表的通配放行漏掉）")
    void myItemsRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/items/mine"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("3. 我的发布：只返回自己的，且不脱敏")
    void myItemsOnlyReturnsOwn() throws Exception {
        mockMvc.perform(get("/api/items/mine")
                        .header("Authorization", bearer(studentA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(itemA.getId()))
                .andExpect(jsonPath("$.data.content[0].contactPhone").value("13900000001"));
    }

    @Test
    @DisplayName("4. 我的发布详情：改 id 看别人的 → 404/40401")
    void myItemDetailRejectsOthers() throws Exception {
        mockMvc.perform(get("/api/items/mine/" + itemB.getId())
                        .header("Authorization", bearer(studentA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    @DisplayName("5. 公开详情：匿名仍可看 → 200，且联系方式脱敏")
    void publicDetailStillWorks() throws Exception {
        mockMvc.perform(get("/api/items/" + itemA.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.contactPhone").value("139****0001"));
    }

    @Test
    @DisplayName("6. 用户列表：学生 → 403/40301；管理员（无 admin:list）→ 403/40301")
    void userListRequiresAdminList() throws Exception {
        mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(studentA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(admin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("7. 用户列表：超管 → 200，支持按学号/昵称搜索")
    void superAdminCanListUsers() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", bearer(superAdmin))
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist());

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", bearer(superAdmin))
                        .param("keyword", "9400001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].studentNo").value("9400001"));
    }

    @Test
    @DisplayName("8. 权限矩阵：超管 → 200，四个角色齐全；学生 → 403/40301")
    void permissionMatrixIsReadableBySuperAdminOnly() throws Exception {
        mockMvc.perform(get("/api/admin/permissions")
                        .header("Authorization", bearer(superAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[3].role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data[3].count").value(17));

        mockMvc.perform(get("/api/admin/permissions").header("Authorization", bearer(studentA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    @DisplayName("9. 分页边界：pageSize 超过上限被压到 50")
    void pageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", bearer(superAdmin))
                        .param("page", "1")
                        .param("pageSize", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(50));
    }

    @Test
    @DisplayName("10. 我的发布：管理员没有 item:read-own → 403/40301")
    void adminCannotUseMyItems() throws Exception {
        mockMvc.perform(get("/api/items/mine").header("Authorization", bearer(admin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        assertThat(itemRepository.findAll()).isNotEmpty();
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
