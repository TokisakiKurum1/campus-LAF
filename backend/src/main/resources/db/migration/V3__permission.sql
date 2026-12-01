-- =====================================================================
-- V3__permission.sql  权限点与角色授权（v1.1 追加，2 张表）
-- 依据：docs/04-权限.md（v0.1）第 1 节权限点清单、第 2 节角色权限矩阵
-- 说明：业务表仍为 12 张，本迁移只追加"权限定义"两张配置表；
--       docs/06-数据模型.md 的字段口径与命名风格保持一致（InnoDB + utf8mb4）。
--       种子数据由 dev profile 的 config/DataSeeder#ensurePermissions 幂等写入。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 13. permission 权限点定义（36 个 P0 权限点，代码与 docs/04-权限.md 完全一致）
-- ---------------------------------------------------------------------
CREATE TABLE permission (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    code        VARCHAR(64)  NOT NULL COMMENT '权限点，格式 模块:动作，如 item:create',
    module      VARCHAR(32)  NOT NULL COMMENT '模块：auth/item/dict/help/upload/claim/handover/review/admin/audit',
    action      VARCHAR(48)  NOT NULL COMMENT '动作：login/create/read-own/...',
    name        VARCHAR(80)  NOT NULL COMMENT '中文名称',
    description VARCHAR(255) NULL COMMENT '一句话说明，对应文档第 1 节',
    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (code),
    KEY idx_permission_module (module),
    CONSTRAINT ck_permission_code CHECK (code LIKE '%:%')
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '权限点定义';

-- ---------------------------------------------------------------------
-- 14. role_permission 角色授权（角色 × 权限点，唯一约束保证不重复）
--    GUEST 是匿名访客的伪角色（app_user.role 不会取该值），
--    仅用于把文档第 2 节的"游客"一列物化，便于核对权限矩阵。
-- ---------------------------------------------------------------------
CREATE TABLE role_permission (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    role          VARCHAR(20) NOT NULL COMMENT '角色：GUEST/STUDENT/ADMIN/SUPER_ADMIN',
    permission_id BIGINT      NOT NULL COMMENT '关联 permission.id',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role, permission_id),
    KEY idx_rp_permission (permission_id),
    CONSTRAINT ck_rp_role CHECK (role IN ('GUEST', 'STUDENT', 'ADMIN', 'SUPER_ADMIN')),
    CONSTRAINT fk_rp_permission FOREIGN KEY (permission_id) REFERENCES permission (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色授权（角色 × 权限点）';
