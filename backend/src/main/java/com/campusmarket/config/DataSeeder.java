package com.campusmarket.config;

import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.entity.Permission;
import com.campusmarket.entity.RolePermission;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.repository.PermissionRepository;
import com.campusmarket.repository.RolePermissionRepository;
import com.campusmarket.security.RoleAuthority;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开发环境种子数据初始化器。
 *
 * <p>只在 {@code dev} profile 下执行，生产（prod）与本地无库模式（local）都不会触发。</p>
 *
 * <p><b>幂等</b>：入口先补齐权限点与角色授权（与账号无关，旧库升级也会补），
 * 再判断 app_user 是否已有数据，有就整体跳过业务种子；整个方法在一个事务里，
 * 中途失败会回滚，下次启动可以从零再来，不会留下"半套数据"导致主键/唯一键冲突。</p>
 *
 * <p><b>命名口径</b>：本系统没有"商品/订单/角色表"——商品即失物信息（item），
 * 订单即认领单（claim），三种角色由 app_user.role 取值表达（STUDENT / ADMIN / SUPER_ADMIN）；
 * 36 个权限点与四角色的授权矩阵落库到 permission / role_permission，内容与
 * docs/04-权限.md 完全一致。测试数据全部为合成数据，不含真实姓名与手机号。</p>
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

    /** 游客（匿名访客）可用的权限点，docs/04-权限.md 第 2 节"游客"列，共 5 个。 */
    private static final List<String> GUEST_PERMISSION_CODES = RoleAuthority.GUEST;

    /** 学生用户 27 个：游客的 5 个 + 交易与本人操作类 22 个。 */
    private static final List<String> STUDENT_PERMISSION_CODES = RoleAuthority.STUDENT;

    /** 管理员 13 个：只含审核与处置能力，不含任何交易类权限点。 */
    private static final List<String> ADMIN_PERMISSION_CODES = RoleAuthority.ADMIN;

    /** 超级管理员 16 个：管理员 13 个 + 账号管理与审计 3 个（超集关系）。 */
    private static final List<String> SUPER_ADMIN_PERMISSION_CODES = RoleAuthority.SUPER_ADMIN;

    private final AppUserRepository appUserRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final ItemRepository itemRepository;
    private final ClaimRepository claimRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        // 权限点属于配置数据，与业务种子分开：账号已存在（含旧版本升级）时也要补齐，且可重复执行
        ensurePermissions();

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
        // 口令不落日志：测试账号口令见 README（仅本地开发），日志里只说明"已写入加密串"
        log.info("[DataSeeder] 测试账号口令已用 BCrypt 写入，口令本身不打印；如需登录请查阅 README 的开发账号说明");
    }

    /**
     * 幂等初始化权限点与角色授权，内容与 docs/04-权限.md 第 1、2 节完全一致。
     *
     * <p>幂等方式：以 {@code permission.code} 为唯一键，缺什么补什么，已存在的不覆盖；
     * 角色授权以 {@code (role, permission_id)} 唯一键判重。因此重复启动只会打印计数，
     * 不会产生重复行或唯一键冲突。</p>
     */
    private void ensurePermissions() {
        record Perm(String code, String name, String description) {
        }
        List<Perm> dictionary = List.of(
                new Perm("auth:login", "提交登录", "提交学号与口令换取 JWT，首次登录即完成本校身份绑定"),
                new Perm("auth:logout", "退出登录", "记录一条退出日志并让前端丢弃令牌（服务端无状态）"),
                new Perm("auth:me", "读取本人资料", "读取当前登录人的 id、昵称、角色与认证状态"),
                new Perm("item:read-public", "浏览公开信息", "浏览与检索\"已公开/认领中\"的信息列表，支持关键词与多条件筛选"),
                new Perm("item:read-detail", "查看公开详情", "查看\"已公开/认领中\"信息的详情（联系方式为脱敏值）"),
                new Perm("dict:read", "读取字典", "读取分类与校园地点字典，供筛选与发布表单使用"),
                new Perm("help:read", "读取使用说明", "读取使用说明、线下领取流程、招领点位置与开放时间"),
                new Perm("item:create", "发布信息", "发布失物招领或寻物启事，创建后进入\"待审核\""),
                new Perm("item:read-own", "查看本人发布", "查看自己发布的全部信息（含待审核、被驳回原因），不受\"仅已公开\"限制"),
                new Perm("item:update-own", "编辑本人信息", "编辑自己发布的信息；公开字段变更会重新进入待审核"),
                new Perm("item:close-own", "下架本人信息", "主动下架自己发布的信息（已公开 → 已关闭）"),
                new Perm("item:resubmit-own", "重新提交审核", "把被驳回的自己的信息重新提交审核"),
                new Perm("item:duplicate-own", "复制重发", "复制自己的一条信息为新草稿并重新走审核"),
                new Perm("item:renew-own", "续期", "为临近过期的信息延长有效期，重新计算 30 天"),
                new Perm("upload:image", "上传图片", "上传单张不超过 2MB 的图片，单帖最多 10 张"),
                new Perm("claim:create", "发起认领", "对一条信息提交认领单，附独有特征与凭证"),
                new Perm("claim:list-received", "查看收到的认领", "查看自己发布的信息下收到的全部认领单"),
                new Perm("claim:list-mine", "查看我的认领", "查看自己作为申请人提交的全部认领单"),
                new Perm("claim:read", "查看认领详情", "查看认领单详情；被接受后可见对方完整联系方式"),
                new Perm("claim:accept", "接受认领", "接受一条认领单，同信息其余待处理认领单自动置为已取消"),
                new Perm("claim:reject", "拒绝认领", "拒绝一条认领单并填写原因"),
                new Perm("claim:withdraw", "撤回认领", "撤回自己提交的待处理认领单"),
                new Perm("claim:cancel", "取消认领", "交接完成前取消已被接受的认领单"),
                new Perm("claim:confirm", "确认完成", "交接后双方各自点击确认，认领单流转到\"已完成\""),
                new Perm("evaluation:create", "评价交接", "对已完成的认领单评价发布者：1~5 分 + 不超过 200 字，一条认领单只能评价一次"),
                new Perm("handover:write", "填写交接表单", "填写交接时间、地点与备注；每次保存追加一个历史版本"),
                new Perm("handover:read", "查看交接表单", "查看当前生效的交接表单内容"),
                new Perm("handover:read-history", "查看交接历史", "按时间倒序查看交接表单的全部历史版本"),
                new Perm("review:list", "查看待审核列表", "按状态与时间筛选待审核的信息"),
                new Perm("review:approve", "通过审核", "通过一条待审核信息并使其公开"),
                new Perm("review:reject", "驳回审核", "驳回一条待审核信息并填写原因"),
                new Perm("review:batch", "批量审核", "对最多 50 条信息批量通过或驳回"),
                new Perm("item:takedown", "下架信息", "对已公开信息执行下架并记录原因"),
                new Perm("item:read-full", "查看信息全量", "在管理端查看含完整联系方式的详情"),
                new Perm("admin:create", "新增管理员", "新增管理员账号并授予内容审核或账号管理范围"),
                new Perm("admin:list", "查看管理员名单", "查看全部管理员及其授权范围"),
                new Perm("audit:read", "查看操作日志", "按操作人、对象与时间检索审计日志")
        );

        Map<String, Permission> permissions = new LinkedHashMap<>();
        for (Permission permission : permissionRepository.findAllByOrderBySortOrderAsc()) {
            permissions.put(permission.getCode(), permission);
        }

        int created = 0;
        int sortOrder = 10;
        for (Perm perm : dictionary) {
            if (!permissions.containsKey(perm.code())) {
                int colon = perm.code().indexOf(':');
                Permission permission = new Permission();
                permission.setCode(perm.code());
                permission.setModule(perm.code().substring(0, colon));
                permission.setAction(perm.code().substring(colon + 1));
                permission.setName(perm.name());
                permission.setDescription(perm.description());
                permission.setSortOrder(sortOrder);
                permissions.put(perm.code(), permissionRepository.save(permission));
                created++;
            }
            sortOrder += 10;
        }

        int granted = 0;
        granted += grantRole("GUEST", GUEST_PERMISSION_CODES, permissions);
        granted += grantRole("STUDENT", STUDENT_PERMISSION_CODES, permissions);
        granted += grantRole("ADMIN", ADMIN_PERMISSION_CODES, permissions);
        granted += grantRole("SUPER_ADMIN", SUPER_ADMIN_PERMISSION_CODES, permissions);

        log.info("[DataSeeder] 权限点就绪：定义 {} 个（本次新增 {} 个），授权新增 {} 条；"
                        + "当前授权数 游客 {}、学生 {}、管理员 {}、超级管理员 {}",
                dictionary.size(), created, granted,
                rolePermissionRepository.countByRole("GUEST"),
                rolePermissionRepository.countByRole("STUDENT"),
                rolePermissionRepository.countByRole("ADMIN"),
                rolePermissionRepository.countByRole("SUPER_ADMIN"));
    }

    /**
     * 给一个角色补齐缺失的授权行；已存在的 (role, permission_id) 跳过。
     *
     * @return 本次新增的授权行数
     */
    private int grantRole(String role, List<String> codes, Map<String, Permission> permissions) {
        int granted = 0;
        for (String code : codes) {
            Permission permission = permissions.get(code);
            if (permission == null) {
                throw new IllegalStateException("权限点未定义，无法授权：" + code);
            }
            if (!rolePermissionRepository.existsByRoleAndPermissionId(role, permission.getId())) {
                RolePermission grant = new RolePermission();
                grant.setRole(role);
                grant.setPermissionId(permission.getId());
                rolePermissionRepository.save(grant);
                granted++;
            }
        }
        return granted;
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
