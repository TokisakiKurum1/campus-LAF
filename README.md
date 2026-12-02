# 校园失物招领（campus-LAF）

面向本校学生的校园失物招领平台。学生在平台上发布**寻物启事**或**失物招领**，系统帮助失主与拾主互相匹配，通过认领申请、凭证核验与线下交接，把捡到的东西还回去。

核心闭环只有一条：

> **发布 → 匹配 → 认领 → 交接 → 关闭**

项目的角色划分、功能模块、核心数据、外部依赖与上线风险，统一记录在 [docs/00-全景图.md](docs/00-全景图.md)，本 README 只做入门索引。

## 目标用户

- 本校在读学生：丢东西的失主、捡到东西的拾主
- 内容审核员：学生会 / 勤工助学岗，负责内容复核
- 保卫处 / 失物招领中心：贵重物品的线下保管与发还
- 系统管理员：账号、权限、字典与数据维护

## 文档索引

| 文档 | 说明 |
|---|---|
| [docs/00-全景图.md](docs/00-全景图.md) | 项目全景：角色、模块、数据、外部能力、上线风险 |
| [docs/01-需求.md](docs/01-需求.md) | 需求文档：用户故事（按模块）、状态流转、MVP 范围、验收标准、待确认问题 |
| [docs/02-架构.md](docs/02-架构.md) | 技术栈、系统架构图、后端分层与目录、接口规范、环境划分、安全约定 |
| [docs/03-状态机.md](docs/03-状态机.md) | 失物信息与认领单的状态流转、谁能做、前置条件与并发规则 |
| [docs/04-权限.md](docs/04-权限.md) | 权限点清单、角色权限矩阵、数据权限规则、接口与权限点对照，以及"管理员不参与交易"的业务红线 |
| [docs/05-接口清单.md](docs/05-接口清单.md) | P0 功能的 RESTful 接口契约：路径、方法、权限与状态变更对照 |
| [docs/06-测试报告.md](docs/06-测试报告.md) | 测试范围、各模块用例与通过情况、service 层覆盖率、问题修复记录与遗留风险（数字取自真实运行） |
| [docs/07-数据模型.md](docs/07-数据模型.md) | P0 的 12 张表结构、表关系、枚举对照、索引与"唯一已确认认领单"的数据库兜底方案 |
| [skills/api-testing/SKILL.md](skills/api-testing/SKILL.md) | 接口自动测试规范：用例矩阵、两档测试、测试库隔离与交付模板 |
| [skills/code-review/SKILL.md](skills/code-review/SKILL.md) | 代码审查规范：8 个审查维度、P0–P3 严重度、问题表与验证要求 |
| [RULES.md](RULES.md) | 协作与工作方式约定，动手前先读 |
| [prompt-log.md](prompt-log.md) | 需求与提示词记录，便于回溯决策 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |

## 本地运行

### 后端

前置：JDK 21、Maven 3.9。本机已配置 `JAVA_HOME` 与 `MAVEN_HOME`，若在别的机器上，请先保证 `java -version` 与 `mvn -v` 可用。

```powershell
cd backend
mvn test             # 全部单元/接口测试：默认 local profile + mock 仓储，不需要数据库
mvn spring-boot:run  # 启动服务，监听 8080
```

启动后访问 <http://localhost:8080/api/health>，期望返回：

```json
{"code":0,"message":"ok","data":{"status":"up","time":"2026-12-01 20:03:11"}}
```

- 默认 profile 是 `local`：不连接数据库，健康检查可直接跑通。
- 需要连 MySQL 时，先把 `.env.example` 里的 `DB_*`、`JWT_SECRET` 配成环境变量，再以 `mvn spring-boot:run -Dspring-boot.run.profiles=dev` 启动。启动前先建库：`CREATE DATABASE campus_laf DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`
- `dev` 下表结构完全由 Flyway 管理：`V1__init.sql` 建 12 张业务表（含 CHECK 约束、索引与生成列唯一索引），`V2__seed_dict.sql` 导入分类 / 地点 / 帮助页初始数据，`V3__permission.sql` 建 `permission` / `role_permission` 两张权限配置表；`spring.jpa.hibernate.ddl-auto=validate` 只校验、不改表。
- 验证迁移结果：`SHOW TABLES;` 应看到 12 张业务表加 `flyway_schema_history`，并且 `SELECT * FROM flyway_schema_history` 里 `v1`、`v2` 两条 `success = 1`。
- `mvn test` 中的 `PermissionIntegrationTest` 会激活 `test` profile 连**测试库** `campus_laf_test`（Flyway 首次运行自动建表并迁移到最新版本，当前为 v5），运行前先建库：`CREATE DATABASE campus_laf_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`；该测试用 `@Transactional` 自动回滚，不会污染测试库。
- `dev` 启动时还会执行 `config/DataSeeder.java` 写开发种子数据（仅 `dev` profile，`prod` 不会触发；入口先判断账号是否已存在，重复启动只打印「已初始化，跳过」）：
  - 分类补齐到 10 个（V2 已带 7 个，种子补 `SPORTS`、`UMBRELLA`、`JEWELRY`）
  - 账号 22 个：20 名学生 `2024001`–`2024020`、管理员 `admin01`、超级管理员 `root01`，密码统一 `Test@1234`（BCrypt 存储）
  - 失物信息 50 条，覆盖全部 8 种状态；认领单 25 条，覆盖 6 种状态，且与信息状态自洽
  - 全部为合成数据，不含真实姓名与手机号（联系人形如「测试联系人01」，电话为 `1380000xxxx` 占位号段）

### 前端

前置：Node 22、npm 10。首次安装依赖（已切换到 npmmirror 镜像）：

```powershell
cd frontend
npm install
npm run dev      # 启动 Vite，监听 5173
```

启动后打开 <http://localhost:5173/>，首页会请求 `GET /api/items` 展示公开信息；后端未启动时列表为空并提示错误。

约定：`vite.config.js` 把 `/api` 代理到 `http://localhost:8080`；`src/utils/request.js` 统一解包 `{ code, message, data }`，`code !== 0` 时用 `ElMessage` 弹出错误提示。

登录相关页面与约定：

| 路由 | 说明 | 权限 |
|---|---|---|
| `/` | 首页：公开信息卡片流、关键词/分类筛选、分页、发布入口 | 公开 |
| `/items/:id` | 信息详情：完整字段、发布者收到的评价、发起认领 | 公开（认领需登录） |
| `/items/new`、`/items/:id/edit` | 发布 / 编辑失物信息，提交后进入待审核 | 学生 |
| `/login` | 学号 + 密码登录，成功后写入 token | 游客 |
| `/register` | 注册（学号 7–12 位数字、昵称 2–20 字、密码含字母与数字），成功后自动登录 | 游客 |
| `/my/items` | 我的失物信息：列表 + 状态 + 编辑 / 重新提交 / 重新上架 | 学生 |
| `/my/claims` | 我的认领：买家/卖家双视角、接受/拒绝/撤回/取消/确认/评价 | 学生 |
| `/admin/reviews` | 信息审核：待审队列、通过、驳回（原因必填）、按编号违规下架 | 管理员 / 超管 |
| `/admin/users` | 用户管理：学号/昵称搜索、角色调整（不能改自己） | 超管 |
| `/admin/permissions` | 权限配置：只读权限矩阵（角色 × 权限点） | 超管 |
| `/403` | 角色不匹配时的落地页 | 公开 |

- Token 存在 Pinia（`stores/auth.js`）与 `localStorage['laf.token']`；axios 请求拦截器自动附加 `Authorization: Bearer <token>`。
- 路由守卫按 `meta.requiresAuth` / `meta.roles` 判断，未登录跳 `/login?redirect=原地址`，角色不符跳 `/403`；刷新页面时用 `GET /api/auth/me` 恢复用户与权限点。
- 顶部菜单按角色渲染：学生「我的失物信息」「我的认领」，管理员「信息审核」，超级管理员额外「用户管理」「权限配置」；学生额外显示右上角「+ 发布」。
- 响应拦截器遇到 HTTP 401 或业务码 `40101 / 40102 / 40103` 会清登录态并跳回登录页（`src/utils/authEvents.js` 解耦，避免 store ↔ request 循环依赖）。
- 业务页所需的字典（分类、地点）、我的发布、用户列表、权限矩阵接口见 [docs/05-接口清单.md](docs/05-接口清单.md)。
- 可直接用种子账号登录：学生 `2024001`、管理员 `admin01`、超级管理员 `root01`，密码均为 `Test@1234`。

### 生产部署（单端口）

生产环境不需要 Vite 常驻：把前端构建产物放进后端 `static/`，由 Spring Boot 在 8080 同时提供页面与接口。

```powershell
cd frontend
npm run build                                    # 产物在 frontend/dist
Copy-Item dist\* ..\backend\src\main\resources\static -Recurse -Force

cd ..\backend
mvn -DskipTests package
java -jar target/campus-laf-backend-1.0.0-SNAPSHOT.jar
```

- `backend/src/main/resources/static/` 是构建产物，已加入 `.gitignore`，不入库；换机器后重新执行上面的复制即可。
- `config/SpaForwardController.java` 把 `/`、`/login`、`/register`、`/403`、`/my/**`、`/admin/**` 等前端路由 `forward:/index.html`，所以 Vue Router 直接刷新不 404；**它不会吞掉 `/api/**`**，未知接口仍是 JSON 404/401。
- 打包产物只含 `index.html` + `assets/` + `favicon.svg`；`static/` 为空时后端照常启动，只是首页没有页面（接口不受影响）。
- 安全响应头由 `SecurityConfig` 统一设置：`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`X-Request-Id`，CSP 从原来的 `default-src 'none'` 放宽为 `default-src 'self'`（SPA 要加载自己的 js/css），仍禁止外域脚本与 `frame-ancestors`。

运行时需要的环境变量（全部在根目录 `.env.example` 里，每项有中文注释）：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local` | 生产设为 `prod`；`dev` 才会跑 `DataSeeder` 与定时任务 |
| `SERVER_PORT` | `8080` | HTTP 端口 |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `3306` / `campus_laf` | MySQL 连接 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / 无默认 | 数据库账号与口令，口令必须外部注入 |
| `JWT_SECRET` | 无默认 | 至少 32 字节的随机串，缺失或过短启动/首次签发即报错 |
| `JWT_EXPIRES_MINUTES` | `120` | 令牌有效期（分钟） |
| `UPLOAD_DIR` | `uploads` | 图片落盘目录（相对启动目录或绝对路径） |

### Docker 一键启动（MySQL + 应用）

仓库根目录提供 `Dockerfile`（三阶段）与 `docker-compose.yml`，一条命令同时拉起 MySQL 8.0 与应用：

```powershell
Copy-Item .env.example .env      # 首次：填 DB_PASSWORD 与 JWT_SECRET
docker compose up -d --build
docker compose ps                # 等 mysql 变 healthy、app 变 running
docker compose logs -f app       # 看 Flyway 迁移与启动日志
```

- 构建阶段：`node:20-slim` 构建 Vue → `maven:3.9-eclipse-temurin-21` 把 `dist` 复制进 `static/` 打包 JAR → `eclipse-temurin:21-jre` 非 root 运行。
- MySQL：`utf8mb4`、`utf8mb4_0900_ai_ci`、`Asia/Shanghai`，数据卷 `mysql-data` 持久化，宿主端口映射到 **3307**（避开本机已装的 3306）。
- 应用：`depends_on` 等 MySQL 健康后启动，Flyway 自动执行 `V1`–`V5` 迁移；`dev` profile 会跑一次 `DataSeeder`（空库时写入演示数据）。演示编排显式传 `--app.security.login-lock.debug-reset=false`，不暴露 `/api/dev` 调试入口。
- 图片目录挂数据卷 `uploads`；`docker compose down` 保留数据，`down -v` 才会清空。
- 8080 被本机 `mvn spring-boot:run` 占用时先停掉本地进程。

## 目录结构

```
campus-LAF/
├── docs/         # 设计文档与全景图
├── skills/       # 可复用的技能说明
├── prompts/      # 提示词与模板
├── frontend/     # 前端工程
├── backend/      # 后端工程
├── db/           # 数据库脚本
├── README.md
├── RULES.md
├── prompt-log.md
└── CHANGELOG.md
```

> 说明：后端骨架（Spring Boot 4.1.3 + Java 21）与前端骨架（Vue 3 + Vite + Element Plus）均可启动；数据库已由 Flyway 接管，12 张 P0 业务表、2 张权限配置表、评价表与基础字典可在 `dev` profile 下自动迁移，`dev` 启动时另有 `DataSeeder` 写入 22 个测试账号、50 条失物信息、25 条认领单，以及 37 个权限点与 64 条角色授权；业务接口与业务页面仍在逐步补齐。
