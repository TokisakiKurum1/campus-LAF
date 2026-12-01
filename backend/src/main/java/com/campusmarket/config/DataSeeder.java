package com.campusmarket.config;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 开发环境种子数据初始化器。
 *
 * <p>只在 {@code dev} profile 下执行，生产（prod）与本地无库模式（local）都不会触发。</p>
 *
 * <p><b>幂等</b>：入口先判断 app_user 是否已有数据，有就整体跳过；整个方法在一个事务里，
 * 中途失败会回滚，下次启动可以从零再来，不会留下"半套数据"导致主键/唯一键冲突。</p>
 *
 * <p><b>命名口径</b>：本系统没有"商品/订单/角色表"——商品即失物信息（item），
 * 订单即认领单（claim），三种角色由 app_user.role 取值表达（STUDENT / ADMIN / SUPER_ADMIN），
 * 权限点与角色的映射留待第 5 课。测试数据全部为合成数据，不含真实姓名与手机号。</p>
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String RAW_PASSWORD = "Test@1234";
    private static final int STUDENT_COUNT = 20;
    private static final int ITEM_COUNT = 50;

    /** 50 条失物信息的状态分布，覆盖 item 的全部 8 种状态。 */
    private static final List<String> ITEM_STATUS_PLAN = buildItemStatusPlan();

    private final AppUserRepository appUserRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final ItemRepository itemRepository;
    private final ClaimRepository claimRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        long existing = appUserRepository.count();
        if (existing > 0) {
            log.info("[DataSeeder] 已存在 {} 个账号，判定为已初始化，跳过种子数据（幂等）", existing);
            return;
        }

        List<Category> categories = ensureCategories();
        List<Location> locations = locationRepository.findAll(Sort.by(Sort.Direction.ASC, "sortOrder"));
        if (locations.isEmpty()) {
            log.warn("[DataSeeder] 地点字典为空，跳过种子数据；请确认 V2__seed_dict.sql 已执行");
            return;
        }

        String passwordHash = passwordEncoder.encode(RAW_PASSWORD);
        List<AppUser> students = createStudents(passwordHash);
        createAdmins(passwordHash);

        List<Item> items = createItems(students, categories, locations);
        int claimCount = createClaims(students, items);

        log.info("[DataSeeder] 种子数据写入完成：分类 {} 个、地点 {} 个、账号 {} 个（学生 {} + 管理员 1 + 超级管理员 1）、"
                        + "失物信息 {} 条（{} 种状态）、认领单 {} 条（{} 种状态）",
                categories.size(), locations.size(), students.size() + 2, students.size(),
                items.size(), ITEM_STATUS_PLAN.stream().distinct().count(),
                claimCount, 6);
        log.info("[DataSeeder] 测试账号密码统一为 {}，仅限本地开发使用", RAW_PASSWORD);
    }

    /**
     * 分类字典补齐到 10 个：V2 已带 7 个，缺的 3 个在这里补；已存在的不覆盖，保证可重复执行。
     */
    private List<Category> ensureCategories() {
        record Dict(String code, String name, int sortOrder) {
        }
        List<Dict> dictionary = List.of(
                new Dict("CARD", "证件卡片", 10),
                new Dict("ELECTRONICS", "电子设备", 20),
                new Dict("BOOK", "书籍资料", 30),
                new Dict("KEY", "钥匙", 40),
                new Dict("CLOTHING", "衣物", 50),
                new Dict("DAILY", "生活用品", 60),
                new Dict("SPORTS", "运动器材", 70),
                new Dict("UMBRELLA", "雨具", 80),
                new Dict("JEWELRY", "饰品", 90),
                new Dict("OTHER", "其他", 100)
        );
        for (Dict dict : dictionary) {
            if (categoryRepository.findByCode(dict.code()).isEmpty()) {
                Category category = new Category();
                category.setCode(dict.code());
                category.setName(dict.name());
                category.setSortOrder(dict.sortOrder());
                category.setEnabled(true);
                categoryRepository.save(category);
                log.info("[DataSeeder] 补充分类：{} {}", dict.code(), dict.name());
            }
        }
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "sortOrder"));
    }

    private List<AppUser> createStudents(String passwordHash) {
        List<AppUser> students = new ArrayList<>(STUDENT_COUNT);
        LocalDateTime verifiedAt = LocalDateTime.now().minusDays(20);
        for (int i = 1; i <= STUDENT_COUNT; i++) {
            AppUser student = new AppUser();
            student.setStudentNo(String.format("2024%03d", i));
            student.setPasswordHash(passwordHash);
            student.setNickname(String.format("测试学生%02d", i));
            student.setRole("STUDENT");
            student.setStatus("ACTIVE");
            student.setVerifiedAt(verifiedAt);
            students.add(student);
        }
        return appUserRepository.saveAll(students);
    }

    private void createAdmins(String passwordHash) {
        AppUser admin = new AppUser();
        admin.setStudentNo("admin01");
        admin.setPasswordHash(passwordHash);
        admin.setNickname("测试管理员");
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        admin.setVerifiedAt(LocalDateTime.now().minusDays(20));

        AppUser superAdmin = new AppUser();
        superAdmin.setStudentNo("root01");
        superAdmin.setPasswordHash(passwordHash);
        superAdmin.setNickname("测试超级管理员");
        superAdmin.setRole("SUPER_ADMIN");
        superAdmin.setStatus("ACTIVE");
        superAdmin.setVerifiedAt(LocalDateTime.now().minusDays(20));

        appUserRepository.saveAll(List.of(admin, superAdmin));
    }

    private List<Item> createItems(List<AppUser> students, List<Category> categories, List<Location> locations) {
        LocalDateTime now = LocalDateTime.now();
        List<Item> items = new ArrayList<>(ITEM_COUNT);
        for (int i = 0; i < ITEM_COUNT; i++) {
            AppUser publisher = students.get(i % students.size());
            Category category = categories.get(i % categories.size());
            Location location = locations.get(i % locations.size());
            String status = ITEM_STATUS_PLAN.get(i);
            boolean lost = i % 2 == 0;

            Item item = new Item();
            item.setPublisherId(publisher.getId());
            item.setType(lost ? "LOST" : "FOUND");
            item.setCategoryId(category.getId());
            item.setLocationId(location.getId());
            item.setTitle((lost ? "寻物：" : "招领：") + category.getName() + " #" + String.format("%02d", i + 1));
            item.setDescription("种子测试数据第 " + (i + 1) + " 条：" + (lost ? "寻找" : "拾获") + "一件"
                    + category.getName() + "，用于本地联调，描述不含任何真实个人信息。");
            item.setEventTime(now.minusDays(1L + i % 20).minusHours(i % 12));
            item.setContactName("测试联系人" + String.format("%02d", i + 1));
            item.setContactPhone(String.format("1380000%04d", i + 1));
            item.setStatus(status);
            item.setVersion(0);

            if (!"PENDING_REVIEW".equals(status)) {
                item.setPublishedAt(now.minusDays(1L + i % 15));
            }
            if ("EXPIRED".equals(status)) {
                item.setPublishedAt(now.minusDays(40));
                item.setExpireAt(now.minusDays(2));
            } else if (item.getPublishedAt() != null) {
                item.setExpireAt(item.getPublishedAt().plusDays(30));
            }
            if ("REJECTED".equals(status)) {
                item.setRejectReason("种子数据：描述信息不足（示例驳回原因）");
            }
            if ("CLOSED".equals(status)) {
                item.setCloseReason("种子数据：发布者已找回");
            }
            if ("TAKEN_DOWN".equals(status)) {
                item.setCloseReason("种子数据：管理员下架（示例）");
            }
            items.add(item);
        }
        return itemRepository.saveAll(items);
    }

    /**
     * 认领单覆盖 6 种状态（PENDING / ACCEPTED / COMPLETED / REJECTED / CANCELLED / EXPIRED），
     * 并与所属失物信息的状态保持一致；两个生成列唯一索引在这里也会被真实数据压一遍。
     */
    private int createClaims(List<AppUser> students, List<Item> items) {
        LocalDateTime now = LocalDateTime.now();
        List<Item> claiming = byStatus(items, "CLAIMING");
        List<Item> returned = byStatus(items, "RETURNED");
        List<Item> published = byStatus(items, "PUBLISHED");
        List<Item> expired = byStatus(items, "EXPIRED");
        List<Claim> claims = new ArrayList<>();

        // ACCEPTED：一条信息只允许一条已接受认领单（uk_claim_active_item）
        if (!claiming.isEmpty()) {
            Claim accepted = newClaim(claiming.get(0), pickClaimant(students, claiming.get(0), 1), "ACCEPTED",
                    "能说出物品内部的标记与颜色（合成数据）");
            accepted.setAcceptedAt(now.minusHours(6));
            claims.add(accepted);
        }

        // PENDING：其余处于 CLAIMING 的信息各挂一条待处理申请
        for (int i = 1; i < claiming.size(); i++) {
            Claim pending = newClaim(claiming.get(i), pickClaimant(students, claiming.get(i), i), "PENDING",
                    "能描述物品外观与丢失位置（合成数据）");
            pending.setExpireAt(now.plusHours(48));
            claims.add(pending);
        }

        // COMPLETED：已归还的信息各有一条完成单，双方都已确认
        for (Item item : returned) {
            Claim completed = newClaim(item, pickClaimant(students, item, 2), "COMPLETED",
                    "提供了物品照片与购买记录（合成数据）");
            completed.setAcceptedAt(now.minusDays(3));
            completed.setPublisherConfirmedAt(now.minusDays(2));
            completed.setClaimantConfirmedAt(now.minusDays(2));
            completed.setCompletedAt(now.minusDays(2));
            claims.add(completed);
        }

        // REJECTED / CANCELLED：挂在仍公开的信息上，不影响其状态
        for (int i = 0; i < 2 && i < published.size(); i++) {
            Claim rejected = newClaim(published.get(i), pickClaimant(students, published.get(i), 3), "REJECTED",
                    "特征描述与实物不符（合成数据）");
            rejected.setRejectReason("种子数据：特征描述与实物不符");
            claims.add(rejected);
        }
        for (int i = 2; i < 4 && i < published.size(); i++) {
            Claim cancelled = newClaim(published.get(i), pickClaimant(students, published.get(i), 4), "CANCELLED",
                    "申请人自行取消（合成数据）");
            cancelled.setCancelReason("种子数据：申请人已线下找回");
            claims.add(cancelled);
        }

        // EXPIRED：超过 48 小时未处理的申请
        for (Item item : expired) {
            Claim timeout = newClaim(item, pickClaimant(students, item, 5), "EXPIRED",
                    "超时未处理（合成数据）");
            timeout.setExpireAt(now.minusDays(1));
            timeout.setInvalidReason("TIMEOUT");
            claims.add(timeout);
        }

        claimRepository.saveAll(claims);
        return claims.size();
    }

    private Claim newClaim(Item item, AppUser claimant, String status, String featureDesc) {
        Claim claim = new Claim();
        claim.setItemId(item.getId());
        claim.setClaimantId(claimant.getId());
        claim.setStatus(status);
        claim.setFeatureDesc(featureDesc);
        claim.setVersion(0);
        return claim;
    }

    /** 取一个不是发布者本人的学生作为申请人。 */
    private AppUser pickClaimant(List<AppUser> students, Item item, int offset) {
        int index = Math.floorMod(item.getId().intValue() + offset, students.size());
        AppUser claimant = students.get(index);
        if (claimant.getId().equals(item.getPublisherId())) {
            claimant = students.get((index + 1) % students.size());
        }
        return claimant;
    }

    private List<Item> byStatus(List<Item> items, String status) {
        return items.stream().filter(item -> status.equals(item.getStatus())).toList();
    }

    private static List<String> buildItemStatusPlan() {
        List<String> plan = new ArrayList<>(ITEM_COUNT);
        addStatus(plan, "PENDING_REVIEW", 6);
        addStatus(plan, "PUBLISHED", 14);
        addStatus(plan, "CLAIMING", 12);
        addStatus(plan, "RETURNED", 7);
        addStatus(plan, "REJECTED", 3);
        addStatus(plan, "CLOSED", 4);
        addStatus(plan, "TAKEN_DOWN", 2);
        addStatus(plan, "EXPIRED", 2);
        return List.copyOf(plan);
    }

    private static void addStatus(List<String> plan, String status, int count) {
        for (int i = 0; i < count; i++) {
            plan.add(status);
        }
    }
}
