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
| [docs/04-数据模型.md](docs/04-数据模型.md) | P0 的 12 张表结构、表关系、枚举对照、索引与"唯一已确认认领单"的数据库兜底方案 |
| [docs/05-接口清单.md](docs/05-接口清单.md) | P0 功能的 RESTful 接口契约：路径、方法、权限与状态变更对照 |
| [RULES.md](RULES.md) | 协作与工作方式约定，动手前先读 |
| [prompt-log.md](prompt-log.md) | 需求与提示词记录，便于回溯决策 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |

## 本地运行

### 后端

前置：JDK 21、Maven 3.9。本机已配置 `JAVA_HOME` 与 `MAVEN_HOME`，若在别的机器上，请先保证 `java -version` 与 `mvn -v` 可用。

```powershell
cd backend
mvn test             # 运行 HealthControllerTest（MockMvc）
mvn spring-boot:run  # 启动服务，监听 8080
```

启动后访问 <http://localhost:8080/api/health>，期望返回：

```json
{"code":0,"message":"ok","data":{"status":"up","time":"2026-12-01 20:03:11"}}
```

- 默认 profile 是 `local`：不连接数据库，健康检查可直接跑通。
- 需要连 MySQL 时，先把 `.env.example` 里的 `DB_*`、`JWT_SECRET` 配成环境变量，再以 `mvn spring-boot:run -Dspring-boot.run.profiles=dev` 启动。启动前先建库：`CREATE DATABASE campus_laf DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`
- `dev` 下表结构完全由 Flyway 管理：`V1__init.sql` 建 12 张表（含 CHECK 约束、索引与生成列唯一索引），`V2__seed_dict.sql` 导入分类 / 地点 / 帮助页初始数据；`spring.jpa.hibernate.ddl-auto=validate` 只校验、不改表。
- 验证迁移结果：`SHOW TABLES;` 应看到 12 张业务表加 `flyway_schema_history`，并且 `SELECT * FROM flyway_schema_history` 里 `v1`、`v2` 两条 `success = 1`。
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

启动后打开 <http://localhost:5173/>，首页会自动请求 `/api/health`（经 Vite 代理到 8080）：

- 后端已启动：页面显示「后端已连接（Spring Boot 4.1.11）」
- 后端未启动：页面显示「后端未连接」，可点「重新检测」重试

约定：`vite.config.js` 把 `/api` 代理到 `http://localhost:8080`；`src/utils/request.js` 统一解包 `{ code, message, data }`，`code !== 0` 时用 `ElMessage` 弹出错误提示。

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

> 说明：后端骨架（Spring Boot 4.1.3 + Java 21）与前端骨架（Vue 3 + Vite + Element Plus）均可启动；数据库已由 Flyway 接管，12 张 P0 表与基础字典可在 `dev` profile 下自动迁移，`dev` 启动时另有 `DataSeeder` 写入 22 个测试账号、50 条失物信息与 25 条认领单；业务接口与业务页面仍在逐步补齐。
