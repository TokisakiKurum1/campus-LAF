# CHANGELOG

本项目变更记录，格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

版本按发布标签分段，最新的在最上面；每段对应 GitHub 上的一个附注标签与提交。
想快速知道"最近改了什么"，先看下面的版本索引，再往下翻到同名小节。

## 版本索引

| 版本 | 日期 | 提交 | 主题 |
|---|---|---|---|
| [1.0.0] | 2026-12-07 | `3ab09d5` | 正式上线：交接表单（S-08）、审计日志查询（SA-02）、Docker 部署实测 |
| [0.9.3] | 2026-12-06 | `25eddae` | DeepSeek AI 助手：分类建议、审核预检、自动撮合、看板简报 |
| [0.9.2] | 2026-12-06 | `d0b6b48` | 期末补齐：信息生命周期、多条件检索、站内消息、统计看板、CI、sql/init.sql |
| [0.9.1] | 2026-12-02 | `22badda` | 图片功能：列表缩略图与详情大图 |
| [0.9.0] | 2026-12-02 | `d2edaca` | 业务页面补齐、单端口托管 SPA、配置环境变量化 |
| [0.8.0] | 2026-12-02 | `c6b13e1` | 安全加固、JaCoCo 覆盖率、MDC 日志与测试报告 |
| [0.6.0] | 2026-12-01 | `f099792` | 核心业务：失物信息发布审核、认领事务、评价，以及两个 skill |
| [0.5.0] | 2026-12-01 | `578514f` | 角色与权限：JWT 注册登录、RBAC、越权测试 |
| [0.4.0] | 2026-12-01 | `22a6022` | 数据库：Flyway 迁移、12 张表、种子数据 |
| [0.3.0] | 2026-12-01 | `af9b66e` | 架构与骨架：Spring Boot 4 + Vue 3 + 架构/接口文档 |
| [0.2.0] | 2026-12-01 | `3f1f498` | 需求文档：用户故事、状态流转、MVP 范围 |

> 注：`v0.7.0` 未单独发布（当轮直接进入第 8 课），标签序列由 `v0.6.0` 跳到 `v0.8.0`；`v0.9.1` 是在 `v0.9.0` 之后补打的图片功能标签。

## [Unreleased]

### 文档
- 新增 `docs/09-目录说明.md`：前后端逐目录/逐包职责、关键入口文件、测试分档，以及「加接口 / 加页面 / 改表」三条最短路径与「不该进 Git 的目录」自查命令
- `README.md` 新增「15 分钟跑起来（新同学从这里开始）」：Docker 与原生两条启动路径、`.env` 逐行注入命令、自检清单与常见卡点；修正过期口径（Flyway V1~V6→V1~V7、测试库 v6→v7、覆盖率 92.8%→80.3% 并说明 AI 服务只覆盖降级分支、数据模型 12 张→17 张）
- `CHANGELOG.md` 按发布标签重排为 11 个版本段（含版本索引表与 11 条 release 链接），255 条既有条目逐字保留、未改写内容

## [1.0.0] - 2026-12-07

> `3ab09d5` · 正式上线：交接表单（S-08）、审计日志查询（SA-02）、Docker 部署实测

### 新增
- 交接表单（S-08）：`PUT /api/claims/{id}/handover` 写入或修改线下交接约定（时间、地点、备注，仅「已接受」可写，每次保存追加一个历史版本）、`GET /api/claims/{id}/handover` 返回当前约定（未填写时 `filled=false`）、`GET /api/claims/{id}/handover/history` 按版本号倒序返回修改历史；权限点复用 `handover:write` / `handover:read` / `handover:read-history`，约定内容双方可读、仅双方可写
- 交接表单前端：`MyClaimsView` 在「已接受」的认领单上提供「交接约定」弹窗（时间、地点、备注 + 历史版本时间线），买家与卖家两个视角共用同一套交互
- 审计日志查询（SA-02）：`GET /api/admin/audit-logs`（仅 `audit:read`，即超级管理员），支持 `operatorId`、`action`、`targetType`、`targetId`、`from` / `to` 与分页，返回操作人昵称；管理员的审核、下架、批量审核、建号与改角色都会出现在这里
- 前端操作日志页：`/admin/audit-logs`，超管菜单新增「操作日志」，支持动作/对象/日期筛选与详情 JSON 弹窗
- 新测试 17 例：`HandoverIntegrationTest` 9（未填写空视图、双方可读可写、历史版本号、非双方 10007、待处理 40901、参数 40001、匿名 401、管理员 403）、`AuditLogIntegrationTest` 8（分页与昵称、三类过滤、日期边界、管理员/学生越权、匿名、分页上限），后端合计 263 例

### 决策
- 交接表单每次保存都追加一条 `handover_revision`，主表只保留当前值：历史不可改写，纠纷时能还原"谁在什么时候改了什么"
- 交接表单保存不发站内消息：`message.type` 的 CHECK 只允许五种既有类型，为一个提示加迁移不值得，改为在「我的认领」里直接看到约定
- 审计日志的日期过滤用「次日零点前」的开区间，不用 `BETWEEN`，避免漏掉当天最后一毫秒的记录

### 变更
- 8 个 local profile 测试补 `@MockitoBean HandoverRepository` 与 `HandoverRevisionRepository`，修复新增 `HandoverServiceImpl` 导致的"无库上下文启动失败"（25 例报错 → 全绿）
- 自动化测试总量 246 → 263 例；`sql/init.sql` 与文档中的用例数字同步更新

### 容器化
- 实测通过（2026-12-07，Docker 29.10.1 / Engine 29.10.1 / WSL2 后端）：`docker compose up -d --build` 成功，`campus-laf-mysql`（3307→3306）与 `campus-laf-app`（8080）均 healthy；空库首启 Flyway 依次执行 V1–V7（`now at version v7`，7 条记录 `success=1`），`DataSeeder` 写入 22 账号 / 10 分类 / 8 地点 / 50 失物信息（8 种状态）/ 25 认领单（6 种状态）/ 37 权限点 / 64 条授权
- 实测验证：`GET /api/health` 200、`GET /` 与 `/login`、`/items/1`、`/admin/dashboard` 均 200（SPA 刷新不回退）、`POST /api/auth/login`（2024001 / Test@1234）返回 28 个权限点、`POST /api/uploads/image` 落盘 `/app/uploads` 且 `GET /uploads/<uuid>.png` 200
- 幂等与持久化实测：`docker compose restart app` 与 `docker compose down`（保留卷）+ `up -d` 后，日志均为 `Schema is up to date. No migration necessary.` + `已存在 22 个账号，判定为已初始化，跳过种子数据（幂等）`；表行数（22/50/25/7）与已上传图片均不变
- 环境处理：直连 Docker Hub 超时（`dial tcp ... registry-1.docker.io:443`），在 `C:\Users\Tokis\.docker\daemon.json` 配 `registry-mirrors`（docker.1ms.run、docker.m.daocloud.io、hub.rat.dev，原文件备份为 `daemon.json.bak-20261207`）后 3 个基础镜像与 `mysql:8.0` 全部拉取成功；首次构建耗时约 6 分钟（含 `npm ci` 133 包与 `mvn dependency:go-offline`）
- 已知告警：容器内 Node 为 v20.20.2，`npm ci` 对 `@vueuse/core@15` 等报 `EBADENGINE`（要求 node≥22），但 Vite 构建仍成功；如需消除可把 Stage 1 换成 `node:22-slim`
- 文档：`README.md` 的 Docker 小节补实测记录表、镜像加速与 8080 占用两个常见问题，迁移范围由 V1–V6 修正为 V1–V7

## [0.9.3] - 2026-12-06

> `25eddae` · DeepSeek AI 助手：分类建议、审核预检、自动撮合、看板简报

### 新增
- AI 助手（DeepSeek，第 11 课）：`ai/AiClient`（JDK HttpClient，超时/非 200/解析失败均降级）、`ai/PiiMasker`（手机号与学号先脱敏再出域）
- AI 分类建议：`POST /api/ai/suggest-category`，发布页「AI 帮我分类」按标题与描述推荐分类/地点（带置信度），点击标签填入，仍可手改
- AI 审核预检：`GET /api/admin/reviews/{itemId}/ai-check`，规则命中（手机号、疑似学号、敏感词、字数过短）始终可用，模型只做补充；审核页「AI 预检」弹窗展示风险等级与建议动作，不改变状态
- AI 撮合：`V7__ai_match.sql` 建 `ai_match` 表；审核通过事务提交后由 `ItemPublishedListener` 异步撮合（`@Async aiExecutor`），相似度 ≥65 才落库并给双方发站内消息；`GET /api/ai/items/{id}/similar` 供详情页「可能相关」使用
- AI 看板简报：`GET /api/admin/stats/insight`，三句话运营摘要（10 分钟缓存），模型不可用时退回 SQL 聚合的规则摘要
- 前端接入：`api/ai.js`、发布页 AI 建议区、审核页 AI 预检弹窗、看板简报卡片、详情页「可能相关」区块
- 新测试 19 例：`PiiMaskerTest` 5、`AiIntegrationTest` 10（全部走降级路径）、`AiMatchServiceTest` 4（假模型客户端验证阈值/落库/通知/去重），后端合计 246 例

### 决策
- AI 复用既有权限点（`item:create` 分类建议、`review:list` 预检、`admin:list` 看板简报），不新增权限点、不改权限矩阵，避免"一个动作两个权限"。
- 撮合用"审核通过事务提交后异步执行"：审核响应不被模型耗时拖慢，模型失败也不影响审核结果；重复审核由 `uk_ai_match_pair` 去重。
- 模型只由后端调用，密钥只从环境变量读；测试环境固定 `app.ai.enabled=false`，测试永不访问真实模型。

### 变更
- `application.yml` 新增 `app.ai`（enabled/api-key/base-url/model/max-tokens/timeout-seconds）；`.env.example` 新增 DeepSeek 段并注明留空即降级；`SecurityConfig` 放行 `GET /api/ai/items/*/similar`。
- 8 个 local profile 测试补 `@MockitoBean AiMatchRepository`，修复"新增仓储导致无库上下文启动失败"的连锁问题。

## [0.9.2] - 2026-12-06

> `d0b6b48` · 期末补齐：信息生命周期、多条件检索、站内消息、统计看板、CI、sql/init.sql

### 新增
- 期末补齐（第 10 课）：信息生命周期 `POST /api/items/{id}/close|duplicate|renew` 与 `ItemExpiryJob`（每 30 分钟扫描 30 天未归还信息，走状态机 `EXPIRE`）
- 多条件检索：`GET /api/items` 支持 `type`、`locationId`、`dateFrom`、`dateTo`、`sort=latest|oldest`，`ItemRepository#searchPublic` 全条件可选
- 统计看板：`GET /api/admin/stats`（信息/认领/用户总量、状态分布、分类分布、近 7 天发布量），前端 `AdminDashboardView` 用 ECharts 画四图 + 指标卡
- 站内消息：`V6__message.sql` 建 `message` 表；认领被接受/拒绝/取消/完成时由 `ClaimServiceImpl` 调 `MessageService.notify` 写入；`GET /api/messages`、`/unread-count`、`POST /{id}/read`、`/read-all`，前端顶栏铃铛显示未读红点
- 帮助中心：`GET /api/help` + 前端 `/help` 页面（领取流程、地点、值班时间、FAQ，读 `help_content`）
- 批量审核：`POST /api/admin/reviews/batch`（单次 ≤50，逐条留痕，部分失败返回 `skippedIds`）
- 退出登录：`POST /api/auth/logout`（无状态 JWT，服务端只记日志）
- `sql/init.sql`：MySQL 8 一键初始化（建库 + 16 张表 + 字典/权限数据 + 标记 Flyway V1–V6 已应用），替代已过期的 `db/schema.sql`、`db/data.sql`
- `.github/workflows/ci.yml`：push/PR 时用 JDK 21 + MySQL 8 service 跑全量测试，上传 JaCoCo 报告并汇总用例数
- 新测试 35 例：`ItemLifecycleIntegrationTest` 9、`ItemSearchFilterIntegrationTest` 6、`HelpAndLogoutIntegrationTest` 3、`AdminBatchReviewIntegrationTest` 6、`StatsIntegrationTest` 4、`MessageIntegrationTest` 7，后端合计 227 例

### 决策
- 信息生命周期三件事：关闭要求"无进行中认领"，避免把已接受的交接单悬空；复制再发布只允许终态（已关闭/已过期/已驳回）并生成新记录，保留原记录可追溯；续期只给"到期前 3 天"窗口，防止无限续期占用搜索位
- 站内消息只做"状态变化通知"（认领接受/拒绝/取消/完成），不做聊天、不做外部推送；消息与业务解耦在 `MessageService`，后续换短信/推送只改这一层
- 统计看板权限用 `hasAnyAuthority('review:list','admin:list')`：管理员需要看板但不应拥有人事类权限；超管额外拥有 `admin:list`
- 初始化脚本 `sql/init.sql` 记录 Flyway V1–V6 为已应用：既让手工初始化后的库能直接启动，也避免与 Flyway 的迁移记录冲突

### 变更
- 删除过期的 `db/schema.sql`、`db/data.sql`（仍是第一版单表设计），数据库初始化统一由 `sql/init.sql` 与 Flyway 承担
- `ItemRepository#searchPublic` 由 3 个参数扩为 `categoryId/type/locationId/keyword/dateFrom/dateTo`（均可空），`ItemService#listPublic` 同步改签名；`ItemServiceImpl` 注入 `ClaimRepository` 以支持"关闭前检查进行中认领"
- `StatsController` 权限从只认 `admin:list` 改为 `review:list` 或 `admin:list`，修复管理员打开看板 403
- `SpaForwardController` 路由清单补 `/help`、`/admin/dashboard`、`/items/new`、`/items/{id}`、`/items/{id}/edit`
- `SecurityConfig` 放行 `GET /api/help`；`/api/items/{id}` 匿名放行收窄为正整数路径，避免把 `/api/items/mine` 一并公开
- 前端 `App.vue` 重构导航与消息铃铛；`ItemListView` 增加类型/地点/日期区间/排序筛选；`MyItemsView` 增加封面列与关闭/复制/续期操作

## [0.9.1] - 2026-12-02

> `22badda` · 图片功能：列表缩略图与详情大图

### 新增
- 图片功能：列表卡片顶部缩略图（16:10 封面、类型角标、右上「n 张」徽标、hover 轻微放大），详情页大图 + 缩略图切换（16:9 contain、当前序号、点击切换），发布/编辑表单最多 9 张、可设封面与删除
- `components/ItemImage.vue`：统一图片组件，`loading="lazy"` + `decoding="async"`，加载失败自动切占位块与文案
- 图片与条目关联：`POST/PUT /api/items` 新增 `images` 数组（≤9，只接受本系统上传接口返回的 `/uploads/{uuid}.{ext}`），写入 `attachment`（`owner_type=ITEM`、`sort_order` 保序）；`ItemResponse` 新增 `images`，列表/我的发布一页一次批量查询避免 N+1
- `ItemImageIntegrationTest`：7 例，覆盖发布带图、列表/详情带图且脱敏、编辑覆盖/保留、外链拒绝、超过 9 张拒绝；后端测试合计 192 个用例全部通过
- dev 演示数据：`backend/uploads/` 生成 6 张演示图片，脚本 `INSERT ... SELECT ... WHERE NOT EXISTS` 为 item 2/16/17/18/31/32 各挂一张，另有一条带 2 张图的新建示例（id=51）

### 变更
- 图片：`ItemServiceImpl#create` 改为先校验 `images` 再落库，避免非法地址留下"幽灵"记录（测试实测：非法数组时 item 仍被写入）；`update` 以 `null` 表示不改图、空数组表示清空、数组表示整体覆盖
- 图片：`vite.config.js` 增加 `/uploads` 代理到 `http://localhost:8080`，否则开发态缩略图 404
- 图片：8 个 local 档测试（无 JPA）补 `@MockitoBean AttachmentRepository`；`ItemServiceImplTest` 构造参数同步
- 图片：`frontend/dist` 重新构建（33 个文件）并复制到 `backend/src/main/resources/static/`
- 图片：`docs/05-接口清单.md` 公开列表/详情、发布、编辑、上传四行补 `images` 语义（第一张作缩略图、≤9、外链 `40001`、null/空数组/覆盖）

## [0.9.0] - 2026-12-02

> `d2edaca` · 业务页面补齐、单端口托管 SPA、配置环境变量化

### 新增
- 业务页面：首页卡片流（关键词/分类筛选、分页）、信息详情（含发布者评价、发起认领）、发布/编辑表单、我的失物信息（编辑/重新提交/重新上架）、我的认领（买家/卖家双视角与全部动作）、信息审核（通过/驳回/按编号下架）、用户管理（搜索 + 改角色）、权限矩阵（只读，角色 × 权限点）
- 页面所需接口：`GET /api/items/mine`、`GET /api/items/mine/{id}`（`item:read-own`）、`GET /api/dict/categories`、`GET /api/dict/locations`（公开）、`GET /api/admin/users`（`admin:list`）、`GET /api/admin/permissions`（`admin:list`，数据源 `RoleAuthority`）
- 前端支撑：`api/items.js`、`api/claims.js`、`api/admin.js`、`stores/dict.js`、`components/StatusTag.vue`、`utils/format.js`
- `PageApiIntegrationTest`：10 例，覆盖字典匿名可读、我的发布鉴权与归属、公开详情脱敏、用户列表/权限矩阵的角色边界、`pageSize` 上限
- `config/SpaForwardController`：显式列出前端路由并 `forward:/index.html`，生产由 Spring Boot 用 8080 同时提供页面与接口，Vue Router 刷新不再 404
- `.env.example` 重写为四段（应用 / MySQL / JWT / 文件上传），每项一行中文注释，新增 `SERVER_PORT`、`UPLOAD_DIR`，并给出 PowerShell 注入环境变量的示例
- `SpaForwardingIntegrationTest`（5 例）：SPA 路由转发到 `index.html`、静态资源放行、`/api/**` 不被吞、CSP 与安全头仍生效；后端测试合计 175 个用例全部通过

### 决策
- 端口也走 `${SERVER_PORT:8080}`：容器平台按环境注入端口是常态，yml 里留死值等于把部署方式写死
- `DB_PASSWORD` 与 `JWT_SECRET` 不设默认值：宁可启动时明确报「未配置」，也不让生产悄悄跑在演示口令上
- SPA 转发使用显式路由清单而非 `/**`：通配会把不存在的 `/api/**` 变成 200 的 HTML，破坏接口 404/401 语义；代价是新增前端路由需在 `SpaForwardController` 加一行
- CSP 由 `default-src 'none'` 放宽为 `default-src 'self'`：页面要加载自己的 js/css、Element Plus 会注入行内样式；`frame-ancestors 'none'`、`nosniff`、`DENY` 保持不变

### 变更
- `SecurityConfig` 放行 SPA 路由与静态资源：`GET /`、`/login`、`/register`、`/403`、`/my/**`、`/admin/**`、`/index.html`、`/assets/**`、`/favicon.svg`、`/favicon.ico`
- `.gitignore` 运行时产物段补 `backend/src/main/resources/static/`：前端构建产物不入库，换机器重新 `npm run build` 后复制即可
- `application.yml` 的 `server.port` 改 `${SERVER_PORT:8080}`；`application-dev.yml` 的 `DB_*` 保留本地默认值，`DB_PASSWORD` 仍无默认
- 文档：`README.md` 增「生产部署（单端口）」与环境变量表；`docs/02-架构.md` §6 端口改环境变量并新增 6.1 环境变量清单、6.2 前端静态托管；`docs/06-测试报告.md` 增补充运行记录（175 例，service 覆盖率不变）

### 容器化
- `Dockerfile`：三阶段构建——`node:20-slim` 构建 Vue、`maven:3.9-eclipse-temurin-21` 把 `dist` 复制进 `static/` 并打包 JAR、`eclipse-temurin:21-jre` 以非 root 用户运行；构建缓存按依赖清单分层
- `.dockerignore`：排除 `.env`、`target/`、`node_modules/`、`dist/`、`static/`、文档与技能目录，缩小构建上下文
- `docker-compose.yml`：`mysql:8.0`（utf8mb4、`utf8mb4_0900_ai_ci`、`Asia/Shanghai`、`mysqladmin ping` 健康检查、`mysql-data` 数据卷、宿主 3307）+ `app`（`depends_on: condition: service_healthy`、Flyway 自动迁移、8080、`uploads` 数据卷、`bash /dev/tcp` 健康检查、显式关闭 `/api/dev` 调试入口）
- 决策：前端在镜像构建期嵌入 JAR（不额外跑 Nginx）；口令与 JWT 密钥只从 `.env` 读取，compose 里用 `${VAR:?}` 强制校验，不用默认值；MySQL 宿主端口改 3307 以避开本机 3306
- 文档：`README.md` 增「Docker 一键启动（MySQL + 应用）」小节

## [0.8.0] - 2026-12-02

> `c6b13e1` · 安全加固、JaCoCo 覆盖率、MDC 日志与测试报告

### 新增
- `docs/06-测试报告.md`：一次全量运行的真实结果——31 个测试类 / 170 个用例、service 层行覆盖率 92.8%、主要问题与修复、遗留风险（数字取自 `surefire-reports` 与 `jacoco.csv`）
- `security/LoginAttemptService`：登录失败计数（键 = `学号@来源IP`，5 次失败锁定 15 分钟），成功登录清零；锁定期返回 `42901`
- `backend/src/main/resources/db/migration/V5__audit_action_role_update.sql`：放宽 `audit_log.ck_audit_action`，加入 `ADMIN_ROLE_UPDATE`
- `controller/AdminUserController#updateRole` 写操作改由 `admin:create` 守卫，并新增"不能修改自己""变更写 `audit_log`"两条约束
- 测试新增 `AdminRoleUpdateIntegrationTest`（4 例），后端测试合计 112 个用例全部通过
- `security/LoginAttemptService` 改为可配置：锁定时长 `app.security.login-lock.minutes`（默认 10）、总开关 `enabled`、调试重置 `debug-reset`；锁定提示按配置的分钟数生成
- `security/RequestBodySizeLimitFilter`：非 multipart 请求在安全链之前按 `Content-Length` 拒绝，超过 `app.http.max-request-body`（默认 100KB）返回 `413/41301`
- `security/SecurityConfig` 启用安全响应头：`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'`、`Referrer-Policy: strict-origin-when-cross-origin`
- `common/ErrorCode.PAYLOAD_TOO_LARGE(41301)`：请求体过大，已登记到 `docs/02-架构.md` 5.2
- `controller/DevLoginAttemptController`：`POST /api/dev/login-attempts/reset`（仅 dev/test 且 `debug-reset=true` 时存在），返回锁定时长与开关状态，便于调试
- 测试新增 5 个类共 10 例：`LoginLockoutIntegrationTest`（2）、`SecurityHeadersIntegrationTest`（2）、`RequestBodySizeLimitIntegrationTest`（3）、`ResponseDtoContractTest`（2）、`FrontendTemplateSafetyTest`（1）；后端测试合计 122 个用例全部通过
- `pom.xml` 接入 `org.jacoco:jacoco-maven-plugin:0.8.13`：`prepare-agent` 采集、`report` 绑定 `test` 阶段，排除 `config/**`、`dto/**`、`entity/**`，报告输出到 `target/site/jacoco/`（HTML/CSV/XML），不做 `check` 阻断构建
- 测试补齐 6 个类共 42 例，消灭 7 个零覆盖接口：`ItemResubmitRelistIntegrationTest`（7）、`ClaimActionIntegrationTest`（10，拒绝/撤回/取消交接）、`ClaimQueryIntegrationTest`（8，收到申请/我的认领/详情 404 与 401）、`AdminReviewQueueIntegrationTest`（6，待审队列与驳回/下架越权）、`EdgeCasesIntegrationTest`（9，重复注册/伪造令牌/翻页上限/404/匿名写/重复接受/非双方确认）、`ClaimExpiryJobTest`（2，定时任务接线）；后端测试合计 164 个用例全部通过
- 覆盖率基线：service 业务层行覆盖率 92.4%（487/527）、分支 66.9%，全项目行覆盖率 90.9%（739/813）

### 决策
- 登录限流按「学号 + 来源 IP」计数而不是只按学号：只按学号会让攻击者用一个不存在的学号把真实用户锁死（拒绝服务），带上来源 IP 后正常用户换网络仍可登录
- 锁定提示与凭据错误分开：`40104` 只表示"这次没对上"，`42901` 表示"已被临时锁定"，但两者都不透露学号是否存在
- 写操作不再复用只读权限点：修改角色属于 `admin:create`（人员与权限管理），`admin:list` 只用于查看
- 角色变更必须"留痕 + 不能改自己"：前者保证提权可追溯，后者避免唯一超管把自己降级后无人可恢复
- 审核留痕的 action 白名单随功能扩展走迁移（V5），不改已执行的 V1：Flyway 校验和不允许回改历史脚本
- 登录锁定窗口由 15 分钟下调为 10 分钟并改为配置项：时长是运营参数，写死在常量里每次调整都要改代码
- 普通请求体 100KB 与图片 2MB 分成两道限制：统一门槛会连带卡住图片上传，统一放宽又让 JSON 接口失去保护
- 纯 API 也下发 CSP（`default-src 'none'`）：只影响"把接口响应当页面打开"的场景，前端页面策略仍由前端自身或静态服务器负责
- 调试重置入口用"profile + 配置开关"双重条件：生产两条都不满足，因此不会留下"清零登录锁定"的后门

### 变更
- `docs/02-架构.md` 5.2 增 `41301`，§7.4 增登录限流、普通请求体上限、安全响应头三条基线；`docs/05-接口清单.md` 登录行改为 10 分钟并注明调试重置方式
- `application.yml` 增 `app.security.login-lock`（enabled / minutes / debug-reset）与 `app.http.max-request-body: 100KB`；`application-dev.yml`、`src/test/resources/application-test.yml` 打开 `debug-reset`
- `AuthServiceImpl` 的登录失败分支统一走 `loginFailure(remaining)`：学号不存在与密码错误共用同一套处理，达到上限那一次返回 `42901` 并带上配置的分钟数
- `AuthServiceImplTest` 适配新构造参数 `new LoginAttemptService(true, 10)`，与生产默认 10 分钟窗口保持一致
- `ResponseDtoContractTest` 用反射检查 dto 包内所有 `*Response` record 的组件名，而不是扫源码文本——`UserResponse` 的 Javadoc 里写了"刻意不包含 passwordHash"，文本匹配会误报
- 测试覆盖：接入 JaCoCo 后把 ClaimServiceImpl 从 67.5% 补到 94.7%、ClaimExpiryJob 从 0% 补到 100%，service 层行覆盖率由 79.9% 提升到 92.4%
- 文档编号调整：`docs/06-数据模型.md` 顺延为 `docs/07-数据模型.md`，06 号改用于测试报告；`README.md` 索引、`docs/02-架构.md`、`docs/04-权限.md` 内的引用同步
- 全量重跑并落盘测试报告：`mvn -B -ntp test` → `Tests run: 170, Failures: 0, Errors: 0`，BUILD SUCCESS（Total time 1:09）；JaCoCo 重算后 service 层 515/555 行（92.8%）、分支 159/238（66.8%），全项目 777/851（91.3%）

## [0.6.0] - 2026-12-01

> `f099792` · 核心业务：失物信息发布审核、认领事务、评价，以及两个 skill

### 新增
- `backend/src/main/resources/db/migration/V4__claim_review.sql`：`claim_review` 表（`claim_id` 唯一、评分 `CHECK 1~5`、四个外键），支撑"每条认领单只能评价一次"
- `com.campusmarket.entity.ClaimReview` 与 `repository/ClaimReviewRepository`（`existsByClaimId`、按被评价人倒序分页）
- `dto/ReviewCreateRequest`（`@NotNull @Min(1) @Max(5)`、内容 ≤200 字）、`dto/ReviewResponse`（含评价人昵称与时间）
- `service/EvaluationService` / `impl/EvaluationServiceImpl`：只有申请人能评价、仅"已完成"可评、重复评价 `40903`、不能评价自己（MySQL 8.0.29 不允许 CHECK 引用带级联外键的列，改在服务层兜底）
- `controller/EvaluationController`：`POST /api/claims/{id}/reviews`（`evaluation:create`）、`GET /api/users/{id}/reviews`（公开分页，匿名可访问）
- 权限点新增 `evaluation:create`（仅学生），权限点 36 → 37、学生 27 → 28、授权 63 → 64
- 测试新增 `ClaimReviewCreateIntegrationTest`（8）、`PublisherReviewListIntegrationTest`（6），后端测试合计 104 个用例全部通过

### 决策
- 失物信息的状态流转集中到 `service/ItemStatusMachine` 一张配置表（11 个动作 × 18 条边），Service 不再写散落的 if 判断；非法流转统一抛 40901（对应需求里的 code 2001）
- 图片上传的业务上限定为单张 2MB（Q7 原为 5MB，本轮按指令下调），容器 `multipart` 上限 10MB 只作兜底，超限一律返回 `10008` 而不是 500
- 认领（订单）模块按"竞单"语义实现：**发起申请不改信息状态**（保持已公开），只有发布者确认时信息才变"认领中"；这样多个申请可以同时存在，符合"先到先得、由发布者挑选"的线下事实
- 接受一条认领后，其余待处理申请置为**已取消**（`cancel_reason` 记"该信息已被其他申请人确认"）而不是"已失效"：申请人主动撤回与被动落选都属"取消"，"失效"只留给超时与信息下架等系统原因
- 管理员与超管只增授只读 `claim:read`，`claim:create/accept/...` 等写操作一律不授予，保持"管理员不参与交易"红线
- 认领单超时任务默认只在 `dev` 开启（`app.scheduler.enabled`），测试与生产默认关闭，避免测试上下文被后台线程干扰、生产按需显式打开
- 评价权限点用新前缀 `evaluation:create` 而不是 `review:*`：后者已被"审核"占用（`review:list/approve/reject/batch`），同名会让"审核失物信息"与"评价发布者"混成一个权限
- 评价只对"已完成"认领单开放、且只有申请人能评，发布者不反向评价——先按"买家评价卖家"单边模型落地，双盲评价留给 P1
- "不能评价自己"没有建数据库 CHECK：MySQL 8.0.29 报 3823（`CHECK` 不能引用带 `ON UPDATE CASCADE` 外键的列），实测建表直接失败，改由服务层判断
- `claim_review.rating` 用 `INT` 而非 `TINYINT`：Hibernate 把 `Integer` 校验成 `INTEGER`，`TINYINT` 会让 `ddl-auto=validate` 启动失败
- 并发防重以数据库唯一索引为准：Service 层"先查后插"只负责友好提示，真正兜底靠唯一索引 + 捕获 `DataIntegrityViolationException` 转 `40903`，不让竞态穿透成 `50002`
- 状态写入一律经状态机（含系统联动）：下架导致的认领单失效也走 `OrderStatusMachine.INVALIDATE`，代码里不出现裸状态字符串

### 变更
- `skills/api-testing/SKILL.md`：接口自动测试规范——何时该写、两档测试（mock / 真库）的判定口诀、4+1 用例矩阵与错误码对照、测试库与数据隔离约定、可直接照抄的 `ItemCreateIntegrationTest` 骨架、交付输出与汇报模板、本项目实测 6 个坑、8 条自查清单
- `ItemCreateIntegrationTest`（4 例）与 `ReviewApproveIntegrationTest`（2 例）：按上述规范样例化，覆盖「正常 / 参数错误 / 未登录 / 无权限」与「状态不允许且回查数据未被改动」，后端测试合计 37 个用例全部通过
- `service/ItemStatusMachine`：9 个状态、11 个动作（submit/approve/reject/offline/relist/close/reserve/release/sold/expire/revert）、18 条流转边，`next()` 校验唯一合法边；`DRAFT` 仅作内存起点，不落库（先审后发）
- `ItemService` 补齐列表与详情：`GET /api/items` 只返回「已公开/认领中」，支持分类、关键词与 `latest` 排序（非法排序返回 `40001`）；`GET /api/items/{id}` 非公开状态返回 `40401`，联系方式统一 `maskPhone` 脱敏
- `ItemRepository#searchPublic` / `searchPending`、`ClaimRepository#findByItemIdAndStatus`、`AuditLogRepository`
- `ItemController` 新增 `POST /api/items/{id}/resubmit`（已驳回→待审核）与 `POST /api/items/{id}/relist`（已下架→待审核），权限点分别为 `item:resubmit-own`、`item:update-own`
- `AdminReviewController` 按接口清单改挂 `/api/admin`：`GET /api/admin/reviews`（`review:list`）、`POST /api/admin/reviews/{itemId}/approve`、`POST /api/admin/reviews/{itemId}/reject`（`review:reject`）、`POST /api/admin/items/{id}/takedown`（`item:takedown`）
- `ReviewService`：审核通过写 `published_at` 与 30 天 `expire_at`；驳回与下架原因必填（缺失 `40001`）；每次操作写 `audit_log`（`ITEM_APPROVE`/`ITEM_REJECT`/`ITEM_TAKEDOWN`，`detail_json` 记录 from/to）；下架同时把进行中的认领单置为已失效（`invalid_reason=ITEM_TAKEN_DOWN`，受 CHECK 约束只能用枚举值）
- `UploadService` + `UploadController` + `WebConfig`：`POST /api/uploads/image` 校验扩展名与文件头魔数（JPEG/PNG/WEBP），单张 ≤2MB，UUID 重命名落 `uploads/`，通过 `/uploads/**` 只读访问；`application.yml` 增加 `spring.servlet.multipart` 上限与 `app.upload.dir`
- `SecurityConfig` 放行 `GET /api/items`、`GET /api/items/*` 与 `/uploads/**`；`GlobalExceptionHandler` 新增 `MaxUploadSizeExceededException → 10008`
- 测试新增 `ItemStatusMachineTest`（7）、`ItemQueryIntegrationTest`（6）、`ItemReviewIntegrationTest`（6）、`UploadIntegrationTest`（6），后端测试合计 63 个用例全部通过
- 认领（订单）模块：`service/OrderStatusMachine` 10 条流转边、`ClaimService` / `ClaimServiceImpl`（发起、接受、拒绝、撤回、取消、确认、详情、我收到的、我的、两个超时批处理）、`ClaimController` 8 个接口
- `ClaimServiceImpl#accept`：`@Transactional(rollbackFor = Exception.class)` + `ItemRepository#findByIdForUpdate`（`@Lock(PESSIMISTIC_WRITE)`）锁信息行，同一事务内完成 认领单→已接受、信息→认领中、其余待处理申请→已取消；数据库层 `uk_claim_active_item` 生成列唯一索引兜底
- `repository/ClaimRepository` 新增：`findByItemIdAndStatusIn`（含分页版）、`findByClaimantId`、`findReceivedByPublisher`（join item 按发布者反查）、`findByStatusAndExpireAtBefore`、两个 `*ConfirmedAtBefore`
- `config/SchedulingConfig`（`@EnableScheduling`）+ `service/ClaimExpiryJob`（`@Scheduled(fixedRate = 600_000)`，`@ConditionalOnProperty` 由 `app.scheduler.enabled` 控制）：超 48h 未处理 → 已失效（TIMEOUT），一方确认后 48h 未响应 → 自动完成并置 `auto_completed`
- `dto/ClaimCreateRequest`、`dto/CancelRequest`，`dto/ClaimResponse` 扩展为完整视图（含 `statusLabel`、双方确认时间、失效/取消原因、`autoCompleted`）
- `RoleAuthority` 给 `ADMIN` / `SUPER_ADMIN` 增授只读 `claim:read`（处理冒领纠纷查看详情）；授权总数 61 → 63，管理员 13 → 14、超管 16 → 17
- 测试新增 `OrderStatusMachineTest`（17）、`ClaimFlowIntegrationTest`（10，含"两个买家同时申请、发布者确认其一后另一个自动取消"），后端测试合计 90 个用例全部通过
- 文档按实现回写：`docs/01-需求.md` §4.1「已公开→认领中」改为由**发布者确认**触发、§4.2 与 §4.3 第 3 条改为其余申请"已取消"、验收标准 11 同步；`docs/03-状态机.md` 两张流转表与并发规则同步；`docs/05-接口清单.md` 发起认领限定"已公开"、接受认领说明补充悲观锁与生成列兜底、§8.1/§8.2 增补自动取消行；`docs/04-权限.md` 矩阵与合计数改为管理员 14 / 超管 17、红线增加 `claim:read` 只读例外
- 评价模块文档同步：`docs/05-接口清单.md` 第 5 节新增"提交评价""查看某人收到的评价"两行；`docs/04-权限.md` 权限点 36 → 37、学生 27 → 28、§4.4 增两条接口、§6.2 记 v1.3；`docs/06-数据模型.md` 第 0 节新增第 15 张表与 2.13 节（含两条 MySQL 限制说明）
- `V4__claim_review.sql` 在 test 库首次执行失败（3823），清理 `flyway_schema_history` 中 `success=0` 的失败行后重跑；`rating` 由 `TINYINT` 改为 `INT` 以通过 `ddl-auto=validate`
- `SecurityConfig` 放行 `GET /api/users/*/reviews`，与 `GET /api/items/**` 同属公开浏览面
- `skills/code-review/SKILL.md`：代码审查规范——8 个审查维度、P0–P3 严重度、6 条硬性规则、输出格式（问题表 → 已修 → 未修 → 验证）与 8 条自查清单
- 审查修复（失物信息 / 认领单 / 评价三模块）：`ReviewServiceImpl#takedown` 下架联动改走 `OrderStatusMachine.next(..., INVALIDATE)`，不再直写 `"EXPIRED"` 字符串；`ClaimServiceImpl#create` 改用 `findByIdForUpdate` 锁信息行并捕获唯一索引冲突转 `40903`；`ClaimServiceImpl#accept` 增加 `expireAt` 过期校验（不依赖定时任务）；`ClaimServiceImpl#mine` 校验 `role` 只能是 `buyer` / `seller`；`autoCompleteOverdue` 不再回填假的确认时间；`ItemServiceImpl#submit` 重新提交时清空 `rejectReason`；`EvaluationServiceImpl#create` 捕获重复评价的唯一索引冲突转 `40903`
- 测试新增 2 例（`ClaimFlowIntegrationTest`）：接受已超时申请 → `409/40901`；我的认领单 `role` 非法 → `400/40001`；后端测试合计 106 个用例全部通过
- 已知未修（记录在审查报告）：缺"信息 30 天自动过期"定时任务（`ItemStatusMachine.Action.EXPIRE` 无调用方）；`CLAIMING` 状态编辑回待审核与已接受认领单冲突；下架只失效待处理认领单、未处理已接受；`ItemRepository` JPQL 硬编码状态字符串

## [0.5.0] - 2026-12-01

> `578514f` · 角色与权限：JWT 注册登录、RBAC、越权测试

### 新增
- `docs/04-权限.md`：36 个权限点（`模块:动作`）、四种角色的权限矩阵、数据权限与越权返回码、38 个去重接口的权限对照，以及"管理员不参与交易"的红线
- 前端登录注册：`src/views/LoginView.vue`、`RegisterView.vue`，Element Plus 表单校验（学号 7–12 位数字、昵称 2–20 字、密码 ≥8 位且含字母与数字、确认密码一致）
- 前端登录态：`src/stores/auth.js`（token 同时存 Pinia 与 `localStorage['laf.token']`，`loadMe()` 刷新后恢复用户信息）、`src/api/auth.js`
- axios 请求拦截器自动附加 `Authorization: Bearer <token>`；响应拦截器统一处理 `{code,message,data}`，`40101/40102/40103` 或 HTTP 401 触发登出并跳登录页（`src/utils/authEvents.js` 解耦，避免循环依赖）
- 路由守卫：`meta.requiresAuth` 未登录跳 `/login?redirect=...`，`meta.roles` 角色不符跳 `/403`，`meta.guestOnly` 已登录访问登录页回到首页
- 顶部菜单按角色渲染：学生「我的失物信息」「我的认领」；管理员「信息审核」；超级管理员「信息审核」「用户管理」「权限配置」
- 业务页面占位：`MyItemsView`、`MyClaimsView`、`admin/AdminReviewView`、`admin/AdminUsersView`、`admin/AdminPermissionsView`、`ForbiddenView`，复用 `components/PagePlaceholder.vue`
- 补齐越权测试所需的四个真实接口：`ItemController#create`（`POST /api/items`）、`AdminReviewController`（`POST /api/admin/items/{id}/approve`）、`AdminUserController`（`PUT /api/admin/users/{id}/roles`）、`ClaimController`（`GET /api/claims/{id}`）
- `service/ReviewService` / `ClaimService` / `AdminUserService` 及实现：审核通过写入 `published_at` 与 30 天 `expire_at`；认领单详情仅认领人与发布者可见；角色修改限定 STUDENT/ADMIN/SUPER_ADMIN
- `dto/ItemCreateRequest`、`dto/ClaimResponse`、`dto/RoleUpdateRequest`
- `src/test/resources/application-test.yml`：`test` profile 连 `campus_laf_test`，并覆盖 `spring.autoconfigure.exclude` 把 DataSource/JPA 自动配置放回来
- `PermissionIntegrationTest`（7 例）：未登录 401/40101、学生审核 403/40301、跨人改信息 403/10007、管理员发布 403/40301、学生改角色 403/40301、伪造令牌 401/40103 与过期令牌 401/40102、跨人看认领单 403/10007；后端测试合计 31 个用例全部通过

### 决策
- 鉴权取简单方案：权限点写进代码常量 + `@PreAuthorize`，`permission` / `role_permission` 只作清单副本，不在每次请求时查库；出现"按人授权/在线改权限即时生效"需求时再改为登录期从库加载
- 安全层错误码沿用 5 位体系：未认证 `40101`、权限不足 `40301`、非本人 `10007`，不引入 4 位短码；`docs/02-架构.md` 5.2 是唯一编号源，前端只需按 code 判断
- 前端菜单的「商品/订单」沿用 Q13 命名落为「失物信息/认领」：学生看到「我的失物信息」「我的认领」，管理员看到「信息审核」「用户管理」，避免界面出现与本域不符的电商词汇
- 用户管理入口只对超级管理员显示（`admin:list` 本就只授予超管），管理员保留「信息审核」，前端可见性与 `docs/04-权限.md` 权限矩阵对齐——菜单可以少显示，权限判定仍以服务端为准

### 变更
- `docs/04-数据模型.md` 顺延为 `docs/06-数据模型.md`，04 号改用于权限设计（按课程顺序），README、02/05/06 文档内的引用同步更新；已执行的 Flyway 脚本注释保持原样（改动会使校验和失配）
- 权限点从"只在文档与代码里"改为"文档 + 数据库双份"：`permission` / `role_permission` 落库，运行时判定仍以 `@PreAuthorize` 为准；`docs/04-权限.md` 增 §1.8、`docs/06-数据模型.md` 增 2.13/2.14 节与第 0 节清单
- `DataSeeder` 拆成两段：权限点与角色授权先执行（与账号无关，旧库升级也能补齐），业务种子仍以 `app_user` 是否为空整体跳过
- `application.yml` 的 `app.jwt` 配置移入第一个 YAML 文档：此前误放在 `on-profile: "!dev"` 的第二个文档里，`dev` 下整段不生效，导致登录报「JWT_SECRET 未配置」
- `UserResponse.createdAt` 补 `@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")`，与登录、健康检查等响应的时间格式保持一致
- `POST /api/auth/register`、`POST /api/auth/login`、`GET /api/auth/me` 三个认证接口：注册用 Jakarta Validation 校验学号 7–12 位数字、昵称 2–20 字、密码至少 8 位且含字母与数字，新用户自动绑定 `STUDENT`
- `security/JwtService`：HS256 签发，密钥 `JWT_SECRET`、有效期 `JWT_EXPIRES_MINUTES` 只从环境变量读取（默认 120 分钟）；密钥缺失或不足 32 字节时在首次使用时报明确错误
- `security/JwtAuthenticationFilter`：解析 `Authorization: Bearer`，令牌过期返回 40102、非法 40103、账号禁用 40302；每请求回查用户，保证禁用即时生效
- `security/RoleAuthority`：角色到权限点的唯一映射来源，`DataSeeder` 与 JWT 授权共用，避免两处清单漂移
- `service/impl/AuthServiceImpl`：登录失败统一 40104「学号或密码错误」，学号不存在时同样执行一次 BCrypt 比对以抹平响应耗时；登录成功刷新 `last_login_at`
- `AuthServiceImplTest`（8 例）与 `AuthControllerTest`（5 例），后端测试合计 15 个用例全部通过
- `security/RestAuthenticationEntryPoint`、`security/RestAccessDeniedHandler`、`security/SecurityResponseWriter`：未认证与权限不足统一输出 `ApiResponse`（401/403），JSON 写法抽成一处，过滤器与异常处理器共用
- `SecurityConfig` 打开 `@EnableMethodSecurity`，接口权限改为在 Controller 方法上声明 `@PreAuthorize("hasAuthority('模块:动作')")`，不再按 `ROLE_` 名称判断
- `controller/ItemController` + `service/ItemService` / `impl/ItemServiceImpl`：`PUT /api/items/{id}` 作为两层鉴权范例——接口权限 `item:update-own` 由注解拦截，数据权限在 Service 校验 `publisherId`，越权抛 403 + `10007`
- `dto/ItemUpdateRequest`、`dto/ItemResponse`：修改入参与对外视图，时间字段统一 `@JsonFormat`
- `ItemServiceImplTest`（5 例）与 `ItemAuthorizationTest`（4 例），后端测试合计 24 个用例全部通过
- `ItemServiceImpl` 改用 `saveAndFlush`：`@UpdateTimestamp` 在 flush 时赋值，直接 `save` 会让响应里的 `updatedAt` 停留在旧值
- `AuthController#me` 补 `@PreAuthorize("hasAuthority('auth:me')")`，与失物信息接口保持同一套声明方式
- `ItemService` 接口新增 `create(...)`，`ItemServiceImpl#create` 统一落 `PENDING_REVIEW`，等管理员审核后再公开
- 三个 `local` profile 的接口测试补 `@MockitoBean ClaimRepository`，避免新增 `ClaimService` 后测试上下文缺 Bean
- 越权测试的错误码按项目五位体系断言：需求里的 1002 映射为 401xx、1003 映射为 `40301`（接口权限）或 `10007`（非本人数据）

## [0.4.0] - 2026-12-01

> `22a6022` · 数据库：Flyway 迁移、12 张表、种子数据

### 新增
- `docs/07-数据模型.md`：P0 范围的 12 张表结构（字段/必填/说明）、表关系、枚举中英对照、索引清单，以及用生成列 + 唯一索引保证"一条信息同时只有一个已确认认领单"的方案
- `backend/src/main/resources/db/migration/V1__init.sql`：12 张 P0 表（InnoDB + utf8mb4），含 13 条 CHECK 约束、29 个二级索引，以及 `claim` 上两个虚拟生成列 + 唯一索引
- `backend/src/main/resources/db/migration/V2__seed_dict.sql`：分类 7 条、地点 8 条、帮助页 4 条初始数据
- `com.campusmarket.entity`：`BaseEntity` 与 12 张表对应的 JPA Entity（`AppUser`、`StudentVerification`、`AdminGrant`、`Category`、`Location`、`Item`、`Attachment`、`Claim`、`Handover`、`HandoverRevision`、`AuditLog`、`HelpContent`）
- `application.yml` 增加 `spring.jpa.hibernate.ddl-auto=validate` 与 `spring.flyway` 配置，表结构完全由迁移脚本管理
- `pom.xml` 补 `lombok`（optional），供 Entity 使用 `@Getter/@Setter`
- `com.campusmarket.repository`：`AppUserRepository`、`CategoryRepository`、`LocationRepository`、`ItemRepository`、`ClaimRepository`
- `com.campusmarket.config.DataSeeder`：仅 `dev` profile 执行的开发种子数据初始化器，整体事务 + 入口幂等判断，写入 22 个账号（BCrypt 密码）、10 个分类、50 条失物信息（8 种状态）、25 条认领单（6 种状态），数据全部为合成数据
- `security/SecurityConfig` 新增 `PasswordEncoder`（BCrypt，strength 10）Bean，供后续登录与种子数据共用
- `backend/src/main/resources/db/migration/V3__permission.sql`：新增 `permission`（36 个权限点）与 `role_permission`（角色 × 权限点）两张配置表，含 `uk_permission_code`、`uk_role_permission`、`ck_permission_code`、`ck_rp_role` 与外键
- `com.campusmarket.entity.Permission` / `RolePermission` 与 `PermissionRepository` / `RolePermissionRepository`（`findByCode`、`existsByRoleAndPermissionId`、`countByRole`）
- `DataSeeder#ensurePermissions`：按 docs/04-权限.md 幂等写入 36 个权限点与 61 条角色授权（游客 5、学生 27、管理员 13、超管 16），与业务种子解耦——账号已存在时也会补齐，重复启动不产生重复行

### 决策
- 手机号 v1 明文存储 + 接口脱敏，不做列级加密（D-01）
- 图片 v1 不建审核状态列，只做人工抽检（D-02）
- 失物信息不加 `view_count`，排序只用发布时间（D-03）
- 管理员代招领点发布时以本人账号发布，`publisher_id` 即操作人（D-04）

### 变更
- 表结构改由 Flyway 独占：`V1__init.sql` 建表、`V2__seed_dict.sql` 导入字典；Hibernate 仅 `validate`，不再有建表/改表能力
- 分类字典在 `dev` 下由种子补齐到 10 个（V2 迁移仍保持 7 个，避免把开发期数据写进迁移基线）

## [0.3.0] - 2026-12-01

> `af9b66e` · 架构与骨架：Spring Boot 4 + Vue 3 + 架构/接口文档

### 新增
- `docs/02-架构.md`：技术栈、系统架构图、后端分层与目录、接口规范（统一返回/错误码/分页）、环境划分与安全约定
- `docs/05-接口清单.md`：18 条 P0 用户故事对应的 RESTful 接口、权限标签与状态变更对照
- 后端骨架（Spring Boot 4.1.3 + Java 21）：`backend/pom.xml`、`CampusMarketApplication`、`common/`（`ApiResponse`、`ErrorCode`、`BizException`、`GlobalExceptionHandler`）、`dto/HealthResponse`、`controller/HealthController`、`security/SecurityConfig`、分层包占位、`application.yml` 与 `application-dev.yml`
- `GET /api/health` 健康检查与 `HealthControllerTest`（MockMvc 自动测试）
- 根目录 `.env.example`：MySQL 8 连接参数与 `JWT_SECRET` 占位符（`.env` 已在 `.gitignore` 中）
- 前端骨架（Vue 3 + Vite 8 + Element Plus + Pinia + Vue Router + Axios）：`frontend/`，含 `src/views`、`components`、`router`、`stores`、`api`、`utils` 分层
- `vite.config.js`：开发服务器监听 5173，`/api` 代理到 `http://localhost:8080`
- `src/utils/request.js`：统一解包 `{ code, message, data }`，`code !== 0` 与网络异常均用 `ElMessage` 提示
- 首页 `HomeView` + `BackendStatus` 组件：调用 `/api/health` 展示「后端已连接（Spring Boot 4.1.11）」或「后端未连接」，支持手动重新检测

### 决策
- 统一认证只走表单登录，不实现跳转回调（I-01）
- 交接表单保留每次修改的历史，每次保存追加版本记录（I-02）
- 批量审核单次上限 50 条，超出返回 `40001`（I-03）
- "我的认领申请"与认领单详情展示对方昵称，联系方式仍按脱敏规则处理（I-04）

### 变更
- `docs/02-状态机.md` 重命名为 `docs/03-状态机.md`，02 号让位给架构文档（按课程顺序）
- 新增 `docs/02-架构.md`：设计说明；骨架、Flyway 迁移与种子数据已按第 8 节落地
- `RULES.md` 补全：技术栈锁定、后端分层规则、接口约定、安全红线、命名与提交规范（原有 4 条工作方式保留）
- 后端骨架按架构重建：旧包 `com.campus.laf`（Boot 3.3.5）已删除，改为 `com.campusmarket`（Boot 4.1.3）
- Boot 4 适配：`spring-boot-starter-web` → `spring-boot-starter-webmvc`，测试引入 `spring-boot-webmvc-test`，`@AutoConfigureMockMvc` 改用 `org.springframework.boot.webmvc.test.autoconfigure` 包名
- 非 `dev` profile 关闭 DataSource/JPA 自动配置，`/api/health` 未建库也能启动与测试
- Spring Boot 版本 `4.1.11` 在中央仓库不存在，落地为 `4.1.3`（4.1.x 最新可用），`pom.xml` 显式锁定
- Jackson 3（Boot 4 默认）已移除 databind 层日期特性，删除非法的 `spring.jackson.serialization.write-dates-as-timestamps`，时间格式统一由 DTO 上的 `@JsonFormat` 控制
- `local` profile 排除 `UserDetailsServiceAutoConfiguration`，避免启动日志打印随机内存密码（骨架用无状态 JWT，不需要默认用户）
- npm 源切换为 `https://registry.npmmirror.com`（解决默认源下载慢的问题）
- 前端首页展示的后端版本号按需求写死为 `Spring Boot 4.1.11`，实际落地版本为 `4.1.3`（见 `docs/02-架构.md`）

## [0.2.0] - 2026-12-01

> `3f1f498` · 需求文档：用户故事、状态流转、MVP 范围

### 新增
- 项目骨架：`docs/`、`skills/`、`prompts/`、`frontend/` 目录，空目录以 `.gitkeep` 占位
- `README.md`：项目简介与文档索引
- `RULES.md`：协作与工作方式约定
- `prompt-log.md`：需求与提示词记录
- `docs/00-全景图.md`：角色、功能模块、核心数据、外部能力与上线风险
- `docs/01-需求.md`：背景与目标、角色、按模块分组的用户故事、状态流转、MVP 范围、验收标准与待确认问题
- `docs/03-状态机.md`：失物信息与认领单的状态流转、并发规则、异常清单

### 决策
- "已完成"认领单只允许管理员撤销，用户不可自行反悔
- 接受一条认领后，其余待处理申请由系统直接置为已失效
- 学生认证对接学校统一认证，登录即完成本校身份绑定（Q1）
- 所有发布一律先审后发，寻物启事同样需要审核（Q2）
- 联系方式仅在认领单被接受后对申请人与发布者可见，其余场景一律脱敏（Q3）
- 站内约定使用结构化交接表单（时间、地点、备注），不提供聊天与留言板（Q8）
- 交接双确认需双方都点；任一方确认后 48 小时未响应由系统自动完成并标注（Q4）
- 图片单帖最多 10 张、单张不超过 5MB（Q7，是否强制实拍待定）；第 6 课按指令把单张下调为 2MB，见下方"失物信息模块"变更
- 保卫处/招领点不设独立账号，由管理员代操作（Q9）
- 管理员与超级管理员不同批人，超管进 MVP（Q11）
- 账号注销后数据保留 72 小时再清理（Q12，跨月举证能力弱，已标注风险）
- 认领频控采用建议值：处理时限 48h、同一信息累计申请 ≤3 次、冷却 24h（Q5）
- 信息 30 天未归还自动过期并进 v1，到期前 3 天提醒、可一键续期（Q6）
- 分类与地点字典初始清单由管理员提供，v1 直接导入，在线维护仍为 P1（Q10）
- 命名统一为"失物信息 / 认领单"，不再使用"商品/订单"（Q13）


<!-- 版本链接：指向 GitHub 上对应的 release 标签页 -->
[1.0.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v1.0.0
[0.9.3]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.9.3
[0.9.2]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.9.2
[0.9.1]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.9.1
[0.9.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.9.0
[0.8.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.8.0
[0.6.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.6.0
[0.5.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.5.0
[0.4.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.4.0
[0.3.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.3.0
[0.2.0]: https://github.com/TokisakiKurum1/campus-LAF/releases/tag/v0.2.0
