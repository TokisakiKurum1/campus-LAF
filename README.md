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
| [docs/07-数据模型.md](docs/07-数据模型.md) | 17 张业务表结构（12 张 P0 主链路 + 权限/评价/消息/AI 附加表）、表关系、枚举对照、索引与"唯一已确认认领单"的数据库兜底方案 |
| [docs/09-目录说明.md](docs/09-目录说明.md) | **新同学必读**：前后端逐目录职责、关键入口文件、"改东西从哪进"的三条路径 |
| [skills/api-testing/SKILL.md](skills/api-testing/SKILL.md) | 接口自动测试规范：用例矩阵、两档测试、测试库隔离与交付模板 |
| [skills/code-review/SKILL.md](skills/code-review/SKILL.md) | 代码审查规范：8 个审查维度、P0–P3 严重度、问题表与验证要求 |
| [RULES.md](RULES.md) | 协作与工作方式约定，动手前先读 |
| [prompt-log.md](prompt-log.md) | 需求与提示词记录，便于回溯决策 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |

## 15 分钟跑起来（新同学从这里开始）

第一次接手只做三件事：**起环境 → 打开 8080 → 用种子账号登录**。两条路径挑一条，不要混着来。

### 路径 A：有 Docker（最省事，3 条命令）

```powershell
Copy-Item .env.example .env      # 复制后编辑两处：DB_PASSWORD、JWT_SECRET
docker compose up -d --build     # 首次构建约 3–5 分钟
docker compose ps                # 等两个容器都变 healthy
```

打开 <http://localhost:8080/>，用 `2024001 / Test@1234` 登录即可；管理员 `admin01`、超管 `root01` 同密码。
容器会自动跑 Flyway V1–V7 并写入种子数据（`dev` profile），MySQL 映射在宿主 **3307**，不会占用你本机的 3306。

### 路径 B：本机原生跑（需要 JDK 21、Maven 3.9、MySQL 8、Node 22）

```powershell
# 1) 建库（只需一次；已有 campus_laf 可跳过）
mysql -uroot -p -e "CREATE DATABASE campus_laf DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"

# 2) 把 .env 逐行注入当前进程环境（Spring Boot 不会自动读 .env，这一步不能省）
Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
  $k, $v = $_ -split '=', 2
  [Environment]::SetEnvironmentVariable($k.Trim(), $v.Trim(), 'Process')
}

# 3) 启动后端（.env 里自带 SPRING_PROFILES_ACTIVE=dev，会执行 Flyway 迁移 + 种子数据）
cd backend
mvn spring-boot:run
```

> 注入前确认 `.env` 的 `DB_USERNAME` / `DB_PASSWORD` 与你本机 MySQL 一致（`.env.example` 里的 `change-me` 只是占位）；`SPRING_PROFILES_ACTIVE=dev` 决定第 3 步是否连库，缺了它会退回 `local`（不连库、页面无数据）。

前端可二选一：直接用后端托管（生产式单端口，需先 `cd frontend; npm run build` 并把 `dist` 复制到 `backend/src/main/resources/static/`），或开发模式 `cd frontend; npm run dev`（5173，`/api` 代理到 8080）。

### 跑起来后的自检清单

| 检查 | 期望 |
|---|---|
| <http://localhost:8080/api/health> | `{"code":0,"message":"ok","data":{"status":"up",...}}` |
| 用 `2024001 / Test@1234` 登录 | 进入首页，右上角出现「+ 发布」 |
| 用 `admin01` 登录 | 多出「信息审核」「统计看板」菜单 |
| 用 `root01` 登录 | 再多出「用户管理」「操作日志」「权限配置」 |

### 常见卡点

| 现象 | 原因与处理 |
|---|---|
| 启动报 `Could not resolve placeholder 'DB_PASSWORD'` | 没做第 2 步的 `.env` 注入；重开终端后需重新注入 |
| `Port 8080 was already in use` | 上一个后端或 Docker 容器还占着：`docker compose stop` 或结束该进程 |
| 页面能开但接口全红 | 后端没起（只开了 Vite）；先确认 8080 有服务 |
| `Could not connect to MySQL` | 本机 MySQL 不是 Windows 服务，重启后需手动 `mysqld --defaults-file=D:\dev-tools\mysql\my.ini` |
| 前端构建提示 `EBADENGINE` | 本机 Node 低于 22 的告警，不影响构建；升级到 Node 22 即可消除 |

### AI 功能（可选）

在 `.env` 里加 `DEEPSEEK_API_KEY=sk-...` 后重启后端即可启用「智能分类 / 审核预检 / 失物撮合 / 看板简报」。**不配也能正常跑**：四个能力统一降级为 `available=false`，发布与审核不受影响。

更细的逐目录说明见 [docs/09-目录说明.md](docs/09-目录说明.md)。

## 本地运行（分步说明）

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
- 需要连 MySQL 时，先把 `.env.example` 里的 `DB_*`、`JWT_SECRET` 配成环境变量，再以 `mvn spring-boot:run -Dspring-boot.run.profiles=dev` 启动。

初始化数据库有两种方式，任选其一：

```powershell
# 方式一（推荐）：用初始化脚本一次建库 + 建表 + 导入字典与权限，并标记 Flyway V1~V7 已应用
mysql -uroot -p < sql/init.sql

# 方式二：空库启动，让 Flyway 自动迁移（dev profile）
mysql -uroot -p -e "CREATE DATABASE campus_laf DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
```

- `sql/init.sql` 是完整初始化脚本：建库（`utf8mb4_0900_ai_ci`）、18 张表（17 张业务表 + `flyway_schema_history`）、字典与权限数据（分类 10 / 地点 8 / 帮助 4 / 权限点 37 / 角色授权 64），并用 `flyway_schema_history` 记录 V1–V7 已应用，应用启动时不会重复迁移。**它不含演示用户与业务数据**，这些由 `dev` 启动时的 `DataSeeder` 生成。
- `dev` 下表结构完全由 Flyway 管理：`V1__init.sql` 建基础业务表（含 CHECK 约束、索引与生成列唯一索引），`V2__seed_dict.sql` 导入分类 / 地点 / 帮助页，`V3__permission.sql` 建 `permission` / `role_permission`，`V4__claim_review.sql` 建评价表，`V5__audit_action_role_update.sql` 扩充审计动作白名单，`V6__message.sql` 建站内消息表，`V7__ai_match.sql` 建 AI 撮合结果表；`spring.jpa.hibernate.ddl-auto=validate` 只校验、不改表。
- 验证迁移结果：`SHOW TABLES;` 应看到 18 张表（17 张业务表 + `flyway_schema_history`），`SELECT version, success FROM flyway_schema_history;` 七条记录均 `success = 1`。
- 集成测试会激活 `test` profile 连**测试库** `campus_laf_test`（Flyway 首次运行自动建表并迁移到最新版本，当前为 v7），运行前先建库：`CREATE DATABASE campus_laf_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`；测试用 `@Transactional` 自动回滚，不会污染测试库。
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
| `/` | 首页：公开信息卡片流（缩略图 + 状态 + 类型角标）、关键词/类型/分类/地点/日期区间筛选、最新/最早排序、分页、发布入口 | 公开 |
| `/items/:id` | 信息详情：大图相册（缩略图切换）、完整字段、发布者收到的评价、发起认领 | 公开（认领需登录） |
| `/items/new`、`/items/:id/edit` | 发布 / 编辑失物信息，支持最多 9 张图片（前端预检 2MB / jpg-png-webp、可设封面），提交后进入待审核 | 学生 |
| `/login` | 学号 + 密码登录，成功后写入 token | 游客 |
| `/register` | 注册（学号 7–12 位数字、昵称 2–20 字、密码含字母与数字），成功后自动登录 | 游客 |
| `/my/items` | 我的失物信息：封面缩略图、状态、编辑 / 重新提交 / 重新上架 / 关闭 / 复制再发布 / 续期 | 学生 |
| `/my/claims` | 我的认领：买家/卖家双视角、接受/拒绝/撤回/取消/确认/评价；「已接受」可填写交接约定（时间/地点/备注）并查看修改历史 | 学生 |
| `/help` | 帮助中心：领取流程、地点说明、值班时间、常见问题（读 `help_content`） | 公开 |
| `/admin/reviews` | 信息审核：待审队列、单条/批量通过、驳回（原因必填）、按编号违规下架 | 管理员 / 超管 |
| `/admin/dashboard` | 统计看板：ECharts 四图（信息状态饼、分类柱状、近 7 天折线、角色环形）+ 指标卡 | 管理员 / 超管 |
| `/admin/users` | 用户管理：学号/昵称搜索、角色调整（不能改自己） | 超管 |
| `/admin/permissions` | 权限配置：只读权限矩阵（角色 × 权限点） | 超管 |
| `/admin/audit-logs` | 操作日志：按动作/对象/操作人/日期筛选，查看审核、下架、建号与改角色的留痕与详情 JSON | 超管 |
| `/403` | 角色不匹配时的落地页 | 公开 |

- Token 存在 Pinia（`stores/auth.js`）与 `localStorage['laf.token']`；axios 请求拦截器自动附加 `Authorization: Bearer <token>`。
- 路由守卫按 `meta.requiresAuth` / `meta.roles` 判断，未登录跳 `/login?redirect=原地址`，角色不符跳 `/403`；刷新页面时用 `GET /api/auth/me` 恢复用户与权限点。
- 顶部菜单按角色渲染：所有登录用户可见「帮助」；学生「我的失物信息」「我的认领」+ 右上角「+ 发布」；管理员「信息审核」「统计看板」；超级管理员额外「用户管理」「权限配置」。右上角消息铃铛每 60 秒刷新未读数，点击可标记已读。
- 响应拦截器遇到 HTTP 401 或业务码 `40101 / 40102 / 40103` 会清登录态并跳回登录页（`src/utils/authEvents.js` 解耦，避免 store ↔ request 循环依赖）。
- 业务页所需的字典（分类、地点）、我的发布、用户列表、权限矩阵、统计、消息、帮助接口见 [docs/05-接口清单.md](docs/05-接口清单.md)。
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
| `AI_ENABLED` | `true` | 是否启用 AI 助手；设为 `false` 可完全关闭 |
| `DEEPSEEK_API_KEY` | 无默认 | DeepSeek 密钥；**留空即自动降级**，分类建议/审核预检/看板简报退回规则判断，撮合不执行 |
| `DEEPSEEK_BASE_URL` | `https://api.deepseek.com` | 模型网关地址，换代理或私有化部署时改这里 |
| `DEEPSEEK_MODEL` | `deepseek-chat` | 模型名，可在 `.env` 里改成 `deepseek-reasoner` |

### AI 助手（DeepSeek，可选）

四项能力都只由后端调用模型，前端不接触密钥；任何一次调用失败都会被 `AiClient` 吞掉并降级，不影响主流程：

| 能力 | 入口 | 未配置密钥时 |
|---|---|---|
| 发布时推荐分类与地点 | 发布页「AI 帮我分类」 | 按钮提示「AI 未启用」，仍可手动选 |
| 审核预检 | 审核页「AI 预检」 | 只给规则命中（手机号、疑似学号、敏感词、字数过短） |
| 失物 ↔ 招领撮合 | 审核通过后异步执行，详情页「可能相关」 | 不执行，详情页不显示该区块 |
| 看板简报 | 统计看板顶部卡片 | 退回 SQL 聚合生成的规则摘要 |

想真正联调：把 `DEEPSEEK_API_KEY=sk-...` 写进根目录 `.env`（或设成进程环境变量）后重启后端即可；测试环境固定 `app.ai.enabled=false`，不会访问真实模型。

### Docker 一键启动（MySQL + 应用）

仓库根目录提供 `Dockerfile`（三阶段）与 `docker-compose.yml`，一条命令同时拉起 MySQL 8.0 与应用。**本机已于 2026-12-07 实测通过**（Docker 29.10.1 / Engine 29.10.1 / WSL2 后端）：

```powershell
Copy-Item .env.example .env      # 首次：填 DB_PASSWORD 与 JWT_SECRET（两项无默认值，缺了会直接报错）
docker compose up -d --build     # 首次约 5–7 分钟（拉镜像 + npm ci + maven go-offline）
docker compose ps                # 期望 mysql、app 都是 healthy
docker compose logs -f app       # 看 Flyway 迁移与启动日志
```

- 构建阶段：`node:20-slim` 构建 Vue → `maven:3.9-eclipse-temurin-21` 把 `dist` 复制进 `static/` 打包 JAR → `eclipse-temurin:21-jre` 非 root（用户 `app`）运行。
- MySQL：`utf8mb4`、`utf8mb4_0900_ai_ci`、`Asia/Shanghai`，数据卷 `mysql-data` 持久化，宿主端口映射到 **3307**（避开本机已装的 3306）；容器内互访仍用 `mysql:3306`。
- 应用：`depends_on` 等 MySQL 健康后启动，Flyway 自动执行 `V1`–`V7` 迁移；空库时 `dev` profile 的 `DataSeeder` 写入演示数据（22 账号 / 10 分类 / 8 地点 / 50 失物信息 / 25 认领单）。编排显式传 `--app.security.login-lock.debug-reset=false`，不暴露 `/api/dev` 调试入口。
- 图片目录挂数据卷 `uploads`；`docker compose down` 保留数据，`down -v` 才会清空。

实测记录（空库首启）：

| 检查项 | 结果 |
|---|---|
| 容器状态 | `campus-laf-mysql` healthy（3307→3306）、`campus-laf-app` healthy（8080） |
| Flyway | `flyway_schema_history` 7 条记录全 `success=1`，日志 `now at version v7` |
| 表与数据 | 18 张表；账号 22、失物信息 50（8 种状态全覆盖）、认领单 25（6 种状态）、权限点 37、角色授权 64 |
| 接口 | `GET /api/health` 200；`POST /api/auth/login`（2024001 / Test@1234）返回 token 与 28 个权限点 |
| 页面 | `/`、`/login`、`/items/1`、`/admin/dashboard` 均 200（SPA 刷新不回退 404） |
| 上传 | `POST /api/uploads/image` 落盘 `/app/uploads`，`GET /uploads/<uuid>.png` 200 |
| 幂等与持久化 | `restart` 与 `down` + `up` 后日志显示 `Schema is up to date` + `跳过种子数据（幂等）`，行数不变、上传文件仍在 |

两个常见问题的处理：

1. **拉不到 Docker Hub 镜像**（`dial tcp ... registry-1.docker.io:443` 超时）：在 `C:\Users\<你>\.docker\daemon.json` 里加 `"registry-mirrors": ["https://docker.1ms.run", "https://docker.m.daocloud.io", "https://hub.rat.dev"]`，保存后重启 Docker Desktop，`docker info` 的 `Registry Mirrors` 段能看到即可。
2. **8080 被占用**：本机 `mvn spring-boot:run` 或旧容器占着 8080 时，应用会启动失败；先停掉本地进程或 `docker compose down`。首次构建出现 `npm warn EBADENGINE` 属可忽略告警（Vite 构建仍成功），如需彻底消除可把 Dockerfile 的 `node:20-slim` 换成 `node:22-slim`。

## 技术栈

| 层 | 选型 | 说明 |
|---|---|---|
| 后端 | Java 21 + Spring Boot 4.1.3 + Spring Data JPA + Spring Security + Flyway + MySQL 8.0 | 课程要求 Spring Boot 4.x；**4.1.11 在 Maven Central 尚未发布**（4.1.x 当前最高 4.1.3），故按架构文档「取最近可用版本」条款落地 4.1.3，属于 4.x 主线 |
| 前端 | Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios + ECharts | 前后端分离，开发期 Vite 代理，生产期由 Spring Boot 单端口托管 |
| 构建 | Maven 3.9（后端）、npm 10（前端） | 版本以实际运行为准，见 `mvn -v` / `npm -v` |

## 测试与质量

| 项目 | 现状 |
|---|---|
| 后端自动化测试 | 263 例（单元 + 真库集成 + 无库集成 + 静态守护），`mvn -B -ntp test` 全绿 |
| Service 层行覆盖率 | 80.3%（1018/1267，JaCoCo 0.8.13；报告在 `backend/target/site/jacoco/`）。分母含 AI 四个服务，测试环境固定关闭模型调用，因此只覆盖其降级分支；扣除 AI 后其余业务类均在 90%–100% |
| 安全基线 | JWT 无状态鉴权 + `@PreAuthorize` + Service 归属校验；登录限流（5 次 / 10 分钟）；请求体 100KB 上限；图片魔数 + 2MB + UUID 重命名；安全响应头与 requestId 日志 |
| 接口测试规范 | [skills/api-testing/SKILL.md](skills/api-testing/SKILL.md)，每个接口至少正常/参数/未登录/无权限四类用例 |
| 代码审查规范 | [skills/code-review/SKILL.md](skills/code-review/SKILL.md)，8 维度、P0–P3 严重度 |

持续集成：`.github/workflows/ci.yml` 在每次 push / PR 时用 JDK 21 + Maven 启动 MySQL 8 service，执行 `mvn -B -ntp test`。

## 目录结构

```
campus-LAF/
├── docs/         # 设计文档、权限矩阵、接口清单、数据模型、测试报告
├── skills/       # 可复用的技能说明（api-testing、code-review）
├── prompts/      # 提示词与模板
├── frontend/     # 前端工程（Vue 3 + Vite）
├── backend/      # 后端工程（Spring Boot 4）
├── sql/          # 数据库初始化脚本（init.sql）
├── scripts/      # 数据库备份脚本（backup.ps1 / backup.sh）
├── .github/      # CI（JDK 21 + MySQL 8 service 跑全量测试）
├── Dockerfile / docker-compose.yml
├── README.md / RULES.md / CHANGELOG.md / prompt-log.md
```

> 每个目录、每个包具体放什么，以及「加接口 / 加页面 / 改表」该从哪个文件进，见 [docs/09-目录说明.md](docs/09-目录说明.md)。

> 说明：系统已完整实现「发布 → 审核 → 浏览 → 认领 → 交接 → 评价」闭环，包含 17 张业务表（含 `ai_match`）、37 个权限点与 64 条角色授权、图片上传与相册、站内消息、过期任务、统计看板、DeepSeek AI 助手（分类建议 / 审核预检 / 自动撮合 / 看板简报）与 263 例自动化测试；数据库结构由 Flyway V1–V7 管理，也可用 `sql/init.sql` 一次性初始化。
