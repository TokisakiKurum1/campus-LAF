# prompt-log

记录每一次需求、关键提示词与产出，方便回溯"为什么这么做"。

## 记录格式

| 字段 | 说明 |
|---|---|
| 日期 | 需求提出时间 |
| 需求 | 一句话描述要做什么 |
| 关键约束 | 明确不能做什么、必须满足什么 |
| 产出 | 改了哪些文件 / 交付了什么 |
| 备注 | 决策理由、遗留问题 |

## 记录

| 日期 | 需求 | 关键约束 | 产出 | 备注 |
|---|---|---|---|---|
| 2026-12-01 | 梳理校园失物招领全景：角色、模块、数据、外部能力、上线风险 | 用表格输出；先不写代码，不给技术选型 | `docs/00-全景图.md` | 作为后续开发的领域基线 |
| 2026-12-01 | 搭建项目骨架：目录与基础文件 | 只建结构，不写业务代码；空目录放 `.gitkeep` | `README.md`、`RULES.md`、`prompt-log.md`、`CHANGELOG.md`、`docs/`、`skills/`、`prompts/`、`frontend/` | `.gitignore` 已存在且覆盖所需规则，未覆盖重写 |
| 2026-12-01 | 设计失物信息与认领单两张状态机，并列出易漏异常 | 本期无支付与物流，交接线下完成；失物须审核后公开 | `docs/03-状态机.md` | 用户拍板：撤销"已完成"仅限管理员；接受一条认领后其余申请直接失效 |
| 2026-12-01 | 汇总为需求文档：背景、角色、按模块用户故事、状态流转、MVP、验收标准 | 不新增未确认功能；异常处理决定留空待用户提供 | `docs/01-需求.md` | 共 38 条用户故事（P0 18 条）、20 条验收标准、13 个待确认问题 |
| 2026-12-01 | 确认 4 个待定项：认证方式、审核范围、联系方式可见性、站内约定载体 | 结论写入需求文档 8.1 节，问题编号保持不变 | `docs/01-需求.md`（v0.2）、`CHANGELOG.md` | Q1 统一认证、Q2 先审后发、Q3 认领通过后可见、Q8 结构化交接表单 |
| 2026-12-01 | 确认另外 5 项：双确认与失联超时、图片上限、保卫处账号、管理员与超管、注销保留期 | 同上，仍在 8.1 节；同步更新状态机与验收标准 | `docs/01-需求.md`、`docs/03-状态机.md`、`CHANGELOG.md` | Q4 双方都点 + 48h 超时自动完成；Q7 ≤10 张/≤5MB；Q9 不独立账号；Q11 不同批人；Q12 保留 72 小时（已标注举证风险） |
| 2026-12-01 | 确认最后 4 项：认领频控数值、过期天数、字典来源、命名 | 13 项全部确认，需求文档不再有待确认项 | `docs/01-需求.md`、`docs/03-状态机.md`、`CHANGELOG.md` | Q5 48h/3 次/24h；Q6 30 天进 v1；Q10 管理员提供初始字典；Q13 命名为失物信息/认领单 |
| 2026-12-01 | 编写架构设计文档：技术栈、系统架构图、后端分层与目录、接口规范（统一返回/错误码/分页）、环境划分、安全约定 | 只做设计不写代码；包名 com.campusmarket；先定契约再写实现 | `docs/02-架构.md`、`README.md`、`CHANGELOG.md` | 状态机文档顺延为 03；与现有骨架的差异列在第 8 节，作为后续施工清单 |
| 2026-12-01 | 补全 RULES.md：技术栈锁定、后端分层、接口约定、安全红线、命名与提交规范 | 保留原有 4 条工作方式；一页以内；每条具体可检查 | `RULES.md`、`CHANGELOG.md` | 技术栈与 02-架构.md 对齐，冲突时以架构文档为准 |
| 2026-12-01 | 为全部 P0 功能设计 RESTful 接口，输出接口清单 | 表格六列；权限只用五种标签；写接口必须标权限；状态变更须对应状态机 | `docs/05-接口清单.md`、`README.md`、`CHANGELOG.md` | 18 条 P0 全覆盖；当时留 4 个待确认项 I-01~I-04 |
| 2026-12-01 | 确认 4 个接口待定项：认证回调、交接表单历史、批量审核上限、昵称展示 | 结论写入接口清单第 11 节，并回填到对应接口的说明列 | `docs/05-接口清单.md`、`CHANGELOG.md` | I-01 不做回调；I-02 保留历史（新增 `GET /api/claims/{id}/handover/history`，数据模型需 `handover_revision`）；I-03 上限 50；I-04 展示对方昵称 |
| 2026-12-01 | 按架构搭建后端骨架：pom、分层包、统一返回与异常、健康检查、测试 | 使用 Spring Boot 4.1.11 + Java 21；包名 com.campusmarket；未建库时 `/api/health` 也要能跑 | `backend/`、`.env.example`、`docs/02-架构.md`、`RULES.md`、`CHANGELOG.md` | 4.1.11 中央仓库不存在，落地 4.1.3 并同步三处文档；Boot 4 用 `starter-webmvc` 与 `spring-boot-webmvc-test`；旧 `com.campus.laf` 骨架已删除 |
| 2026-12-01 | 搭建前端骨架：Vue 3 + Vite 工程、目录分层、`/api` 代理、axios 统一解包、首页健康检查 | 先不写业务页面；npm 下载慢则切 npmmirror；code≠0 用 ElMessage 提示 | `frontend/`（`package.json`、`vite.config.js`、`src/`）、`README.md`、`CHANGELOG.md` | 依赖版本：vue 3.5.46、vite 8.4.0、element-plus 2.14.9、pinia 4.1.0、vue-router 5.6.0、axios 1.21.1；dev server 5173 已启动并验证 `/api/health` 代理返回 200 |
| 2026-12-01 | 设计 MySQL 8 数据库：表结构、关系、枚举、索引、并发唯一约束 | 只做设计不写 SQL；表数按 P0 接口范围取舍；价格用分（本系统无价格字段，已说明）；密码只存 BCrypt；每表带 created_at/updated_at；用生成列 + 唯一索引保证"一件物品同时只有一个已确认认领单" | `docs/04-数据模型.md`、`README.md`、`CHANGELOG.md` | 落 12 张表：app_user、student_verification、admin_grant、category、location、item、attachment、claim、handover、handover_revision、audit_log、help_content；命名沿用失物信息/认领单（Q13）；文档占 04 号（03 已是状态机） |
| 2026-12-01 | 确认数据模型遗留的 4 个问题 | 全部按建议执行，不引入新表新列 | `docs/04-数据模型.md`（第 9 节）、`CHANGELOG.md` | D-01 手机号 v1 不加密只脱敏；D-02 图片不建审核列；D-03 不加 view_count；D-04 管理员代发以本人账号归属 |
| 2026-12-01 | 用 Flyway 落地数据库：V1 建 12 张表、V2 导入字典、JPA validate 校验、补齐 12 个 Entity | 不修改 docs 里的设计；表结构完全由 Flyway 管理；模板里的"商品/订单"按 Q13 映射为 item/claim | `backend/src/main/resources/db/migration/V1__init.sql`、`V2__seed_dict.sql`、`backend/src/main/java/com/campusmarket/entity/`（13 个文件）、`application.yml`、`pom.xml`、`README.md`、`CHANGELOG.md` | MySQL 8.0.29 实跑：2 条迁移 success=1，12 张表 + 13 条 CHECK；实测 1062 重复拒绝（uk_claim_active_item、uk_claim_active_claimant）与 3819 CHECK 拦截；`mvn test` 2/2 通过，`GET /api/health` 200 |
| 2026-12-01 | 编写开发种子数据 `config/DataSeeder.java`：账号、分类、失物信息、认领单 | 仅 dev profile；密码 BCrypt；幂等（已初始化则跳过）；测试数据不用真实姓名手机号；模板里的角色/商品/订单按主题映射为 app_user.role / item / claim | `backend/src/main/java/com/campusmarket/config/DataSeeder.java`、`repository/`（5 个接口）、`security/SecurityConfig.java`、`README.md`、`CHANGELOG.md` | 实跑：22 账号（20 学生 + admin01 + root01）、10 分类、50 条信息（8 状态）、25 条认领单（6 状态）；二次启动打印"已存在 22 个账号…跳过"，无约束冲突；BCrypt 哈希实测 `matches("Test@1234")=true` |
