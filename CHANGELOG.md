# CHANGELOG

本项目变更记录，格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

## [Unreleased]

### 新增
- 项目骨架：`docs/`、`skills/`、`prompts/`、`frontend/` 目录，空目录以 `.gitkeep` 占位
- `README.md`：项目简介与文档索引
- `RULES.md`：协作与工作方式约定
- `prompt-log.md`：需求与提示词记录
- `docs/00-全景图.md`：角色、功能模块、核心数据、外部能力与上线风险
- `docs/01-需求.md`：背景与目标、角色、按模块分组的用户故事、状态流转、MVP 范围、验收标准与待确认问题
- `docs/02-架构.md`：技术栈、系统架构图、后端分层与目录、接口规范（统一返回/错误码/分页）、环境划分与安全约定
- `docs/03-状态机.md`：失物信息与认领单的状态流转、并发规则、异常清单
- `docs/05-接口清单.md`：18 条 P0 用户故事对应的 RESTful 接口、权限标签与状态变更对照
- 后端骨架（Spring Boot 4.1.3 + Java 21）：`backend/pom.xml`、`CampusMarketApplication`、`common/`（`ApiResponse`、`ErrorCode`、`BizException`、`GlobalExceptionHandler`）、`dto/HealthResponse`、`controller/HealthController`、`security/SecurityConfig`、分层包占位、`application.yml` 与 `application-dev.yml`
- `GET /api/health` 健康检查与 `HealthControllerTest`（MockMvc 自动测试）
- 根目录 `.env.example`：MySQL 8 连接参数与 `JWT_SECRET` 占位符（`.env` 已在 `.gitignore` 中）
- 前端骨架（Vue 3 + Vite 8 + Element Plus + Pinia + Vue Router + Axios）：`frontend/`，含 `src/views`、`components`、`router`、`stores`、`api`、`utils` 分层
- `vite.config.js`：开发服务器监听 5173，`/api` 代理到 `http://localhost:8080`
- `src/utils/request.js`：统一解包 `{ code, message, data }`，`code !== 0` 与网络异常均用 `ElMessage` 提示
- 首页 `HomeView` + `BackendStatus` 组件：调用 `/api/health` 展示「后端已连接（Spring Boot 4.1.11）」或「后端未连接」，支持手动重新检测

### 决策
- "已完成"认领单只允许管理员撤销，用户不可自行反悔
- 接受一条认领后，其余待处理申请由系统直接置为已失效
- 学生认证对接学校统一认证，登录即完成本校身份绑定（Q1）
- 所有发布一律先审后发，寻物启事同样需要审核（Q2）
- 联系方式仅在认领单被接受后对申请人与发布者可见，其余场景一律脱敏（Q3）
- 站内约定使用结构化交接表单（时间、地点、备注），不提供聊天与留言板（Q8）
- 交接双确认需双方都点；任一方确认后 48 小时未响应由系统自动完成并标注（Q4）
- 图片单帖最多 10 张、单张不超过 5MB（Q7，是否强制实拍待定）
- 保卫处/招领点不设独立账号，由管理员代操作（Q9）
- 管理员与超级管理员不同批人，超管进 MVP（Q11）
- 账号注销后数据保留 72 小时再清理（Q12，跨月举证能力弱，已标注风险）
- 认领频控采用建议值：处理时限 48h、同一信息累计申请 ≤3 次、冷却 24h（Q5）
- 信息 30 天未归还自动过期并进 v1，到期前 3 天提醒、可一键续期（Q6）
- 分类与地点字典初始清单由管理员提供，v1 直接导入，在线维护仍为 P1（Q10）
- 命名统一为"失物信息 / 认领单"，不再使用"商品/订单"（Q13）
- 统一认证只走表单登录，不实现跳转回调（I-01）
- 交接表单保留每次修改的历史，每次保存追加版本记录（I-02）
- 批量审核单次上限 50 条，超出返回 `40001`（I-03）
- "我的认领申请"与认领单详情展示对方昵称，联系方式仍按脱敏规则处理（I-04）

### 变更
- `docs/02-状态机.md` 重命名为 `docs/03-状态机.md`，02 号让位给架构文档（按课程顺序）
- 新增 `docs/02-架构.md`：设计说明；骨架已按第 8 节落地，Flyway 迁移脚本待数据模型文档
- `RULES.md` 补全：技术栈锁定、后端分层规则、接口约定、安全红线、命名与提交规范（原有 4 条工作方式保留）
- 后端骨架按架构重建：旧包 `com.campus.laf`（Boot 3.3.5）已删除，改为 `com.campusmarket`（Boot 4.1.3）
- Boot 4 适配：`spring-boot-starter-web` → `spring-boot-starter-webmvc`，测试引入 `spring-boot-webmvc-test`，`@AutoConfigureMockMvc` 改用 `org.springframework.boot.webmvc.test.autoconfigure` 包名
- 非 `dev` profile 关闭 DataSource/JPA 自动配置，`/api/health` 未建库也能启动与测试
- Spring Boot 版本 `4.1.11` 在中央仓库不存在，落地为 `4.1.3`（4.1.x 最新可用），`pom.xml` 显式锁定
- Jackson 3（Boot 4 默认）已移除 databind 层日期特性，删除非法的 `spring.jackson.serialization.write-dates-as-timestamps`，时间格式统一由 DTO 上的 `@JsonFormat` 控制
- `local` profile 排除 `UserDetailsServiceAutoConfiguration`，避免启动日志打印随机内存密码（骨架用无状态 JWT，不需要默认用户）
- npm 源切换为 `https://registry.npmmirror.com`（解决默认源下载慢的问题）
- 前端首页展示的后端版本号按需求写死为 `Spring Boot 4.1.11`，实际落地版本为 `4.1.3`（见 `docs/02-架构.md`）
