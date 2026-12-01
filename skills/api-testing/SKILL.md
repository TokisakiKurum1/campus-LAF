---
name: api-testing
description: 为校园失物招领（campus-LAF）的 Spring Boot 接口编写 JUnit 5 + MockMvc 自动测试时使用。涉及新增/修改 Controller、Service 权限校验、状态流转、参数校验，或需要在交付前用自动测试证明「未登录 401、无权限 403、参数非法 400、状态不允许 409」时加载本技能；也用于把一次手工 curl 验证沉淀成可重复执行的用例。
---

# 接口自动测试规范（JUnit 5 + MockMvc）

## 1. 先用一句话判断要不要写

- 新增 / 修改了 `backend/src/main/java/com/campusmarket/controller/**` 的接口 → 必写。
- 只改了前端、文档、注释 → 不写。
- 接口行为没变、只重构内部实现 → 复用现有测试，补一条覆盖被改分支的用例即可。

## 2. 决策：写哪种测试

| 被测点 | 档位 | 理由 |
|---|---|---|
| 参数校验、`@PreAuthorize` 是否生效、401/403 响应体结构 | **接口测试（mock 仓储）** | 不碰 SQL，单类 < 10s，`local` profile 即可跑 |
| 归属校验（是不是本人）、状态流转、唯一约束、生成列、分页/排序 | **集成测试（test profile 真库）** | 只有真实 SQL 与约束才能证明 |
| Service 内纯分支（不涉及 SQL 语义） | **Service 单元测试（Mockito）** | 最快，断言异常码最直接 |

判定口诀：**这条断言离开数据库还成立吗？** 成立走 mock，不成立走真库。

## 3. 用例矩阵（硬性下限）

每个接口**至少 4 类**；涉及状态变化（审核、接受、拒绝、完成、关闭、撤销、过期）**必须**再加第 5 类。

| # | 用例类型 | 构造方式 | HTTP | code | 必须断言 |
|---|---|---|---|---|---|
| 1 | 正常 | 合法入参 + 有权限的令牌 | 200 | `0` | `data` 里 2~3 个关键字段（id、status、脱敏手机号） |
| 2 | 参数错误 | 缺字段 / 越界 / 格式错 | 400 | `40001` | `message` 含出错字段名；确认数据未落库 |
| 3 | 未登录 | 不带 `Authorization` | 401 | `40101` | 响应体是 `ApiResponse` 结构 |
| 4 | 无权限 | 低权限角色令牌 | 403 | `40301`（角色不够）/ `10007`（不是本人） | 两者要分别有用例，别混为一谈 |
| 5 | 状态不允许 | 非法前置状态下调用 | 409 | `40901` / `40902` | **回查数据未被修改**（不能只看状态码） |

按需补充，有则测、无则不硬凑：

| 场景 | HTTP | code |
|---|---|---|
| 资源不存在 | 404 | `40401` |
| 重复提交 / 唯一键冲突 | 409 | `40903` |
| 令牌过期 / 伪造 | 401 | `40102` / `40103` |
| 账号被禁用 | 403 | `40302` |
| 登录失败（不泄露账号是否存在） | 401 | `40104` |

> 错误码唯一编号源是 `docs/02-架构.md` §5.2。外部需求里的短码按此映射并写进测试注释：`1002 → 401xx`，`1003 → 40301` 或 `10007`。

**可以少于 4 类的例外**（需在汇报里说明理由）：`GET /api/health` 这类无入参、无身份差异的探测接口，保留正常 + 一个失败分支即可。

## 4. 环境与数据隔离

### 4.1 两档测试的固定写法

| 档位 | 注解 | 关键点 |
|---|---|---|
| 接口测试 | `@SpringBootTest` + `@AutoConfigureMockMvc` + `@MockitoBean` 仓储 | 无 `@ActiveProfiles`，走 `local`（不连库）；新增 Service 依赖新仓储时，所有 mock 列表同步补 |
| 集成测试 | 再加 `@ActiveProfiles("test")` + `@Transactional` | 连 `campus_laf_test`；Flyway 首跑自动建表迁移 |

- `@AutoConfigureMockMvc` 的包名是 `org.springframework.boot.webmvc.test.autoconfigure`（Boot 4 变更）。
- 测试库配置固定在 `backend/src/test/resources/application-test.yml`：必须**覆盖** `spring.autoconfigure.exclude`，否则主配置里 `on-profile: "!dev"` 的文档会把 DataSource/JPA 关掉。
- 测试密钥写在 test 配置里，默认 fallback 到 `JWT_SECRET` 环境变量。
- **禁止**把测试指向 `campus_laf`（dev 库）、禁止依赖 `DataSeeder`（它只在 `dev` 生效）、禁止依赖固定自增 id。

### 4.2 每个用例的隔离

1. **首选**：类上加 `@Transactional`，`@BeforeEach` 用 Repository 造数据，方法结束自动回滚。MockMvc 与测试同线程，能看到未提交数据。
2. 需要真提交（验证唯一约束跨事务、异步任务）时，改用 `@Sql` 或 `@AfterEach` 按外键顺序清理：`claim → handover_revision → handover → item → app_user`。
3. `@BeforeEach` 加自愈：先按上述顺序 `deleteAll()` 再插固定前缀数据（学号 `900xxxx`），避免上次异常运行的残留导致唯一键冲突。
4. 分类 / 地点从字典查（`categoryRepository.findByCode("CARD")`），不写死 id。

### 4.3 令牌与请求

- 令牌现签：`jwtService.issue(user).token()`，统一由私有 `String bearer(AppUser user)` 拼接。
- 过期令牌：同一密钥 `Jwts.builder().expiration(过去时间)` 造；伪造令牌：直接传 `not-a-real-jwt`。
- 请求体时间用 ISO（`2026-11-30T09:00:00`）；响应时间格式是 `yyyy-MM-dd HH:mm:ss`，两者不要混。
- 断言只断 `code` + 业务字段；`message` 仅在同一文案是需求（如登录统一提示）时断言。

## 5. 代码骨架（直接照抄改）

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemCreateIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private JwtService jwtService;

    private AppUser student;
    private Long categoryId;
    private Long locationId;

    @BeforeEach
    void setUp() {
        appUserRepository.deleteAll();                 // 自愈：上次异常运行的残留
        student = appUserRepository.saveAndFlush(newUser("9000001", "STUDENT"));
        categoryId = categoryRepository.findByCode("CARD").orElseThrow().getId();
        locationId = locationRepository.findByCode("LIBRARY_1F").orElseThrow().getId();
    }

    @Test
    @DisplayName("1. 正常：学生发布失物信息 → 200/0")
    void studentCanCreateItem() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
    }

    @Test
    @DisplayName("2. 参数错误：手机号格式非法 → 400/40001")
    void invalidPhoneIsRejected() throws Exception {
        mockMvc.perform(post("/api/items")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody().replace("13800000001", "12345")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(containsString("contactPhone")));
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }
}
```

约定：一个接口一个测试类；类内方法顺序与用例清单表一致；方法名 `谁 + 动作 + 期望`；每个方法一个 `@DisplayName("编号. 场景 → HTTP/code")`。

## 6. 输出格式（交付必须按此顺序）

**① 用例清单表**（先表格，后代码）

```markdown
| # | 场景 | 方法 + 路径 | 身份 | 期望 HTTP | 期望 code | 关键断言 |
|---|------|-------------|------|-----------|-----------|----------|
| 1 | 学生发布失物信息 | POST /api/items | 学生 | 200 | 0 | status=PENDING_REVIEW |
```

**② 测试代码**：列新增/修改路径；注释只写「为什么」（为什么这例必须真库、短码怎么映射）。

**③ 运行并汇报**

```powershell
$env:JAVA_HOME='D:\dev-tools\jdk\jdk-21.0.13+9'
$env:Path="$env:JAVA_HOME\bin;D:\dev-tools\maven\apache-maven-3.9.16\bin;$env:Path"
mvn -B -ntp test
```

```markdown
| 测试类 | 用例数 | 结果 |
|---|---|---|
| ItemCreateIntegrationTest | 4 | ✅ |
**Tests run: N, Failures: 0, Errors: 0 — BUILD SUCCESS**
```

失败时：贴原始错误行（不截断）→ 先解释根因 → 再决定改代码还是改断言。**禁止**为了让测试变绿而放宽断言、删用例或加 `@Disabled`。

## 7. 常见坑（本项目实测）

- `No qualifying bean of type '...Repository'`：local 档新增 Service 后，`@MockitoBean` 列表漏补。
- 状态断言读到旧值：Service 更新后用 `saveAndFlush`，否则 `@UpdateTimestamp` 在测试事务里没有 flush 时机。
- 越权用例返回 400 而非 403：请求体先被 `@Valid` 拦下；确认用例带的是合法 body。
- 集成测试仍报连不上库：`application-test.yml` 没覆盖 `spring.autoconfigure.exclude`，或没加 `@ActiveProfiles("test")`。
- 断言 401 体为空：`Invoke-WebRequest` 读不到安全过滤器写的响应体；用 MockMvc 的 `andReturn().getResponse().getContentAsString()` 或 `curl.exe -i`。
- 中文乱码：PowerShell 5.1 控制台按 GBK 解码 UTF-8 日志，属显示问题，文件与断言仍按 UTF-8。

## 8. 自查清单

- [ ] 4 类用例齐（正常 / 参数 / 未登录 / 无权限），状态类接口有第 5 类
- [ ] 「角色不够」(40301) 与「不是本人」(10007) 分别有用例
- [ ] 状态不允许时回查了数据未被修改
- [ ] 集成测试连 `campus_laf_test`，且数据隔离明确、可重复运行
- [ ] 每个方法断言 HTTP + code + 至少一个业务字段
- [ ] 测试类名 / 方法名 / `@DisplayName` 编号与清单表一致
- [ ] `mvn -B -ntp test` 全绿，汇报贴了真实输出
- [ ] 没有放宽断言、没有删用例、没有 `@Disabled` 兜底
