# RULES

本文件约定协作方式与技术红线。所有参与者（包括 AI 助手）动手前先读一遍。
与 [docs/02-架构.md](docs/02-架构.md) 冲突时以架构文档为准，并同步修正本文。

## 1. 先读 docs 再动手

任何改动之前，先阅读 `docs/` 下相关文档，尤其是 [docs/00-全景图.md](docs/00-全景图.md)。
先理解角色、模块、数据与边界，再决定改什么；文档与代码冲突时，先确认以哪边为准，不要"照着代码把文档改圆"。

## 2. 一次只做一件事

一次只推进一个明确的目标：一个功能点、一个 bug、一次重构。
不要把多个不相关的改动混在一起提交；做完一件、验证一件、记录一件，再开始下一件。

## 3. 修改前先列出要改的文件

动手写代码前，先用清单列出**要新增、修改、删除的文件及原因**，确认范围无误后再执行。
范围之外的文件不动；确需扩大范围时，先说明理由。

## 4. 需要执行终端命令时，由我代为执行并解释

遇到需要运行命令（构建、启动、建库、安装依赖、Git 操作等）的步骤，不要让你自己贴命令去跑：
由我直接在终端执行，并解释**这条命令的作用、预期结果、以及失败了意味着什么**。
涉及删除、覆盖、改全局配置等有副作用的命令，执行前会先说明影响。

## 5. 技术栈：不得擅自更换

| 层 | 技术 | 版本 |
|---|---|---|
| 后端语言 | Java | 21 |
| 后端框架 | Spring Boot | 4.1.3 |
| 构建 | Maven | 3.9.x |
| 数据库 | MySQL | 8.0 |
| 持久层 | Spring Data JPA + Flyway | 随 Boot |
| 安全 | Spring Security + JWT | 随 Boot |
| 校验 | Jakarta Validation | 随 Boot |
| 前端 | Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios | 见 02-架构.md |
| 测试 | JUnit 5 + MockMvc + JaCoCo | 随 Boot |

- 换框架、换版本、引入上表之外的依赖，一律算架构变更：先改 `docs/02-架构.md` 写清理由，确认后再动代码。
- 版本说明：Spring Boot 本轮要求 `4.1.11`，但 Maven 中央仓库无此版本（4.1.x 最新 `4.1.3`，另有 4.2.0），故落地 `4.1.3`，`pom.xml` 显式写死，不使用版本区间；4.1.11 发布后再按架构变更流程升级。
- 不允许绕过已选组件"打补丁"：例如绕开 Flyway 手工 `ALTER TABLE`、绕开 JPA 自己写 JDBC 拼 SQL。

## 6. 后端分层规则

- 调用方向只能是 `Controller → Service → Repository`；禁止反向调用，禁止 Controller 直连 Repository。
- Controller 只做四件事：接收参数、`@Valid` 校验、调用 Service、封装 `ApiResponse`；单个方法体不超过 10 行。
- Entity 不离开 Service 层：入参用 `dto.request`，出参用 `dto.response`，不得直接返回实体。
- 写操作在 Service 上标 `@Transactional`；归属校验、"是不是我发的"这类判断必须在 Service，不在 Controller。
- Repository 只放查询与分页，不写业务判断；动态查询用 `Specification`，字段名走白名单。
- 新增工具类前先查 `common/` 与 `support/` 是否已有，不重复造。

## 7. 接口约定

- 路径统一 `/api/**`，资源用复数：`GET /api/items`、`POST /api/items/{id}/claims`。
- 所有响应（含异常）都是 `ApiResponse{code, message, data}`；成功 `code = 0`，失败 `data = null`。
- 新错误码必须先在 `docs/02-架构.md` 5.2 表登记，再写进 `ErrorCode` 枚举；两处不一致视为缺陷。
- 分页固定 `page`（默认 1）、`pageSize`（默认 20、上限 50），列表接口必须分页，禁止全量返回。
- 时间统一 `yyyy-MM-dd HH:mm:ss`、时区 `Asia/Shanghai`；空集合返回 `[]` 不返回 `null`。
- 业务失败抛 `BizException`，由 `GlobalExceptionHandler` 统一转换；Controller 不 `try-catch` 业务异常。
- 新增或修改接口时，同步更新 `docs/02-架构.md` 第 5 节的路径与错误码。

## 8. 安全红线（违反即回退）

- 密码只存 BCrypt 哈希；响应体、日志、异常信息中不得出现明文密码或哈希值。
- `JWT_SECRET` 只从环境变量读取，禁止写进仓库任何文件；令牌有效期 2 小时，载荷中不放手机号、学号等敏感信息。
- 手机号 / 学号默认脱敏（`138****8000`），仅在认领单"已接受"后向双方返回完整值。
- 每个按 id 的写操作都要校验数据归属；`/api/admin/**` 必须加 `@PreAuthorize` 角色限制。
- 权限判定以代码里的权限点常量 + `@PreAuthorize` 为准（简单、无额外 IO、改权限必过编译与测试）；`permission` / `role_permission` 只是清单副本，不参与每次请求的判定。
- 上传只允许 `jpg/jpeg/png/webp`，单张 ≤ 2MB、单帖 ≤ 10 张；文件重命名为 UUID，禁止保留原始文件名。
- 日志不打印密码、令牌、完整手机号；生产关闭 Swagger 与敏感 Actuator 端点，只暴露 `health`。
- `prod` 的连接串、密钥一律走环境变量，yml 中只写 `${...}` 占位，禁止明文入库。

## 9. 命名与提交规范

- 包名根 `com.campusmarket`；类名 `XxxController` / `XxxService` / `XxxServiceImpl` / `XxxRepository` / `XxxRequest` / `XxxResponse`。
- 数据库表名、字段名用 `snake_case`；Flyway 脚本命名 `V{n}__{描述}.sql`，已执行版本只增不改。
- 分支：`main` 保持可运行；功能 `feat/xxx`、修复 `fix/xxx`、文档 `docs/xxx`。
- 提交信息 `<type>: <中文描述>`，`type` 取 `feat` / `fix` / `docs` / `refactor` / `test` / `chore`。
- 一次提交只做一件事，不混前后端无关改动；提交前用 `git status` 确认没有 `.env`、`target/`、`node_modules/`、`uploads/`。
- 代码与文档同时变更时一并提交；里程碑提交后打标签 `vX.Y.Z`。

## 10. 新功能标准流程（10 步，必须按序走）

新增一个功能时，按下面 10 步推进；每一步的产物都要落到仓库里，不能只停留在对话中。

| 顺序 | 做什么 | 本项目的落点 |
|---|---|---|
| 1 | 开分支 | `git switch -c feature/<名字>`；开之前 `main` 必须干净且可运行 |
| 2 | 写清需求 | `docs/01-需求.md` 增用户故事（S-xx）+ 验收标准（"当……时，应该……"） |
| 3 | 设计接口 | `docs/05-接口清单.md` 增行（方法/路径/权限/说明）；新错误码先登记 `docs/02-架构.md` 5.2 |
| 4 | 设计 MySQL 表 | `docs/07-数据模型.md`（本仓 03 号是状态机，数据库设计在 07）+ 新增 `V{n}__描述.sql` |
| 5 | 设计权限 | `docs/04-权限.md` 增权限点与角色矩阵；代码同步 `security/RoleAuthority` 与 `DataSeeder` 的权限字典 |
| 6 | 后端实现 | `entity` / `dto` / `repository` / `service` + `impl` / `controller`，按第 6、7 节分层与接口约定 |
| 7 | 前端实现 | `frontend/src/api`、`views`、`components`、`router` |
| 8 | 写测试并跑通 | `backend/src/test`（JUnit 5 + MockMvc），用例矩阵按 `skills/api-testing/SKILL.md` |
| 9 | 推送并提 PR | 推送特性分支，在 GitHub 开 PR；评审通过后再合并 |
| 10 | 合并、记录、打标签 | 合并 `main`、更新 `CHANGELOG.md`、删除临时分支、打 `vX.Y.Z` 并推送 |

> 第 9 步的 PR 在个人项目里可以简化：至少保留"推分支 → 自评审 diff → 合并"，不要直接改 `main`。

### 10.1 版本号规则（主.次.修）

| 变化 | 升哪一位 | 例子 |
|---|---|---|
| 修复问题，不影响使用 | 修订号 +1 | v0.9.3 → v0.9.4 |
| 新增功能，旧功能照常 | 次版本 +1 | v0.9.4 → v0.10.0 |
| 大改，不向后兼容 | 主版本 +1 | v1.0.0 → v2.0.0 |

- 当前最新是 `v0.9.3`，所以下一个**新增功能**的标签应为 `v0.10.0`，不是 `v0.9.4`。
- 历史标签跳过过 `v0.7.0`（`v0.6.0` 直接到 `v0.8.0`），属于既成事实，不回补。

### 10.2 MySQL + Flyway 维护三条铁律

1. **只增不改**：已执行过的 `V1`–`V7` 永远不改；改表结构必须新增 `V8__xxx.sql`、`V9__xxx.sql`，改旧脚本会因校验和失配导致启动失败。
2. **先备份再迁移**：线上升级执行新迁移前，先跑 `scripts/backup.ps1`（Windows）或 `scripts/backup.sh`（Git Bash / WSL），备份文件落在 `backups/`（已 gitignore）。
3. **提前备好回滚**：每次新增表/字段，在迁移脚本注释或 `CHANGELOG.md` 里写清回滚 SQL，并在本地演练过一次再上线。
