-- =====================================================================
-- V1__init.sql  校园失物招领 · 初始表结构（P0，12 张表）
-- 依据：docs/04-数据模型.md（v0.1）
-- 要求：MySQL 8.0.16+（CHECK 约束从该版本起真正生效）；InnoDB + utf8mb4。
-- 约定：每表 id BIGINT AUTO_INCREMENT，created_at / updated_at 由数据库维护。
-- 说明：本系统没有"商品/订单"，对应 item（失物信息）与 claim（认领单）（Q13）。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. app_user 用户
-- ---------------------------------------------------------------------
CREATE TABLE app_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_no    VARCHAR(32)  NOT NULL COMMENT '学号，登录账号',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希，不存明文',
    nickname      VARCHAR(40)  NOT NULL COMMENT '展示昵称',
    role          VARCHAR(20)  NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT/ADMIN/SUPER_ADMIN',
    phone         VARCHAR(20)  NULL COMMENT '本人联系方式，接口层脱敏',
    avatar_url    VARCHAR(500) NULL COMMENT '头像地址',
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED',
    verified_at   DATETIME     NULL COMMENT '完成学校统一认证的时间，NULL 表示未绑定',
    last_login_at DATETIME     NULL COMMENT '最近登录时间',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_student_no (student_no),
    KEY idx_user_role (role),
    KEY idx_user_status (status),
    CONSTRAINT ck_user_role   CHECK (role IN ('STUDENT', 'ADMIN', 'SUPER_ADMIN')),
    CONSTRAINT ck_user_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户';

-- ---------------------------------------------------------------------
-- 2. student_verification 学生认证绑定（与 app_user 1:1）
-- ---------------------------------------------------------------------
CREATE TABLE student_verification (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT      NOT NULL COMMENT '关联 app_user.id，唯一',
    student_no  VARCHAR(32) NOT NULL COMMENT '认证通过的学号，唯一',
    real_name   VARCHAR(40) NULL COMMENT '统一认证返回的姓名，仅管理员可见',
    college     VARCHAR(80) NULL COMMENT '院系',
    source      VARCHAR(20) NOT NULL DEFAULT 'UNIFIED' COMMENT '认证来源：UNIFIED',
    verified_at DATETIME    NOT NULL COMMENT '认证成功时间',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sv_user (user_id),
    UNIQUE KEY uk_sv_student_no (student_no),
    CONSTRAINT ck_sv_source CHECK (source IN ('UNIFIED')),
    CONSTRAINT fk_sv_user FOREIGN KEY (user_id) REFERENCES app_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '学生认证绑定';

-- ---------------------------------------------------------------------
-- 3. admin_grant 管理员授权（与 app_user 1:1）
-- ---------------------------------------------------------------------
CREATE TABLE admin_grant (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT      NOT NULL COMMENT '被授权账号，唯一',
    scope      VARCHAR(30) NOT NULL COMMENT '权限范围：CONTENT_REVIEW/ACCOUNT_MANAGE/AUDIT_READ',
    granted_by BIGINT      NOT NULL COMMENT '授权人（超级管理员）app_user.id',
    granted_at DATETIME    NOT NULL COMMENT '授权时间',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_grant_user (user_id),
    KEY idx_grant_scope (scope),
    CONSTRAINT ck_grant_scope CHECK (scope IN ('CONTENT_REVIEW', 'ACCOUNT_MANAGE', 'AUDIT_READ')),
    CONSTRAINT fk_grant_user FOREIGN KEY (user_id) REFERENCES app_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '管理员授权';

-- ---------------------------------------------------------------------
-- 4. category 分类字典
-- ---------------------------------------------------------------------
CREATE TABLE category (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    code       VARCHAR(30) NOT NULL COMMENT '英文编码，接口按 code 传参',
    name       VARCHAR(40) NOT NULL COMMENT '中文名',
    sort_order INT         NOT NULL DEFAULT 0 COMMENT '排序，越小越靠前',
    enabled    TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '是否启用',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code),
    KEY idx_category_enabled (enabled, sort_order)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '分类字典';

-- ---------------------------------------------------------------------
-- 5. location 地点字典
-- ---------------------------------------------------------------------
CREATE TABLE location (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    code        VARCHAR(40) NOT NULL COMMENT '英文编码',
    name        VARCHAR(80) NOT NULL COMMENT '中文名',
    campus_area VARCHAR(40) NULL COMMENT '校区/片区',
    sort_order  INT         NOT NULL DEFAULT 0 COMMENT '排序',
    enabled     TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '是否启用',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_location_code (code),
    KEY idx_location_enabled (enabled, sort_order)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '地点字典';

-- ---------------------------------------------------------------------
-- 6. item 失物信息
-- ---------------------------------------------------------------------
CREATE TABLE item (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    publisher_id  BIGINT        NOT NULL COMMENT '发布者 app_user.id',
    type          VARCHAR(10)   NOT NULL COMMENT '类型：LOST 寻物启事 / FOUND 失物招领',
    category_id   BIGINT        NOT NULL COMMENT '分类 category.id',
    location_id   BIGINT        NOT NULL COMMENT '地点 location.id',
    title         VARCHAR(80)   NOT NULL COMMENT '标题',
    description   VARCHAR(1000) NOT NULL COMMENT '描述，公开可检索',
    event_time    DATETIME      NOT NULL COMMENT '丢失/拾获发生时间',
    contact_name  VARCHAR(40)   NOT NULL COMMENT '联系人称呼',
    contact_phone VARCHAR(20)   NOT NULL COMMENT '联系方式，认领接受后对双方明文展示',
    status        VARCHAR(20)   NOT NULL DEFAULT 'PENDING_REVIEW' COMMENT '状态，见 ck_item_status',
    reject_reason VARCHAR(200)  NULL COMMENT '驳回原因',
    close_reason  VARCHAR(200)  NULL COMMENT '关闭/下架原因',
    version       INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    published_at  DATETIME      NULL COMMENT '审核通过时间，列表排序用',
    expire_at     DATETIME      NULL COMMENT '过期时间，发布后 30 天',
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_item_status_created (status, published_at),
    KEY idx_item_category (category_id),
    KEY idx_item_type_status (type, status),
    KEY idx_item_location (location_id),
    KEY idx_item_publisher (publisher_id, status),
    KEY idx_item_expire (status, expire_at),
    CONSTRAINT ck_item_type CHECK (type IN ('LOST', 'FOUND')),
    CONSTRAINT ck_item_status CHECK (status IN ('PENDING_REVIEW', 'PUBLISHED', 'CLAIMING',
                                               'RETURNED', 'REJECTED', 'CLOSED',
                                               'TAKEN_DOWN', 'EXPIRED')),
    CONSTRAINT fk_item_publisher FOREIGN KEY (publisher_id) REFERENCES app_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_item_category FOREIGN KEY (category_id) REFERENCES category (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_item_location FOREIGN KEY (location_id) REFERENCES location (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '失物信息';

-- ---------------------------------------------------------------------
-- 7. attachment 图片附件（多态归属，不建外键）
-- ---------------------------------------------------------------------
CREATE TABLE attachment (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    owner_type VARCHAR(10)  NULL COMMENT '归属类型：ITEM/CLAIM，未绑定为 NULL',
    owner_id   BIGINT       NULL COMMENT '对应 item.id / claim.id',
    url        VARCHAR(500) NOT NULL COMMENT '存储路径或 CDN 地址',
    mime_type  VARCHAR(60)  NOT NULL COMMENT '仅 image/jpeg、image/png、image/webp',
    file_size  INT          NOT NULL COMMENT '字节数，≤ 5MB',
    sort_order INT          NOT NULL DEFAULT 0 COMMENT '单帖内顺序',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_attachment_owner (owner_type, owner_id, sort_order),
    CONSTRAINT ck_attachment_owner_type CHECK (owner_type IS NULL OR owner_type IN ('ITEM', 'CLAIM')),
    CONSTRAINT ck_attachment_owner_pair CHECK (
        (owner_type IS NULL AND owner_id IS NULL)
            OR (owner_type IS NOT NULL AND owner_id IS NOT NULL)
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '图片附件';

-- ---------------------------------------------------------------------
-- 8. claim 认领单
--    两个虚拟生成列 + 唯一索引，由数据库兜底两类并发争抢：
--      uk_claim_active_item     一条信息最多 1 条 ACCEPTED/COMPLETED
--      uk_claim_active_claimant 同一人对同一信息同时最多 1 条 PENDING
-- ---------------------------------------------------------------------
CREATE TABLE claim (
    id                     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_id                BIGINT       NOT NULL COMMENT '被认领的失物信息',
    claimant_id            BIGINT       NOT NULL COMMENT '申请人 app_user.id',
    status                 VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '状态，见 ck_claim_status',
    feature_desc           VARCHAR(500) NOT NULL COMMENT '独有特征，仅发布者与管理员可见',
    reject_reason          VARCHAR(200) NULL COMMENT '被拒原因',
    cancel_reason          VARCHAR(200) NULL COMMENT '取消原因',
    invalid_reason         VARCHAR(50)  NULL COMMENT '失效原因：OTHERS_ACCEPTED/TIMEOUT/ITEM_CLOSED/ITEM_TAKEN_DOWN',
    expire_at              DATETIME     NULL COMMENT '处理时限，创建时 +48h',
    accepted_at            DATETIME     NULL COMMENT '接受时间',
    publisher_confirmed_at DATETIME     NULL COMMENT '发布者确认时间',
    claimant_confirmed_at  DATETIME     NULL COMMENT '申请人确认时间',
    completed_at           DATETIME     NULL COMMENT '完成时间',
    auto_completed         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1 表示 48h 超时自动完成',
    version                INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_item_id         BIGINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('ACCEPTED', 'COMPLETED') THEN item_id ELSE NULL END
        ) VIRTUAL COMMENT '生成列：已接受/已完成时等于 item_id，否则 NULL',
    active_claim_key       VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'PENDING' THEN CONCAT(item_id, '#', claimant_id) ELSE NULL END
        ) VIRTUAL COMMENT '生成列：待处理时记录 item#claimant，否则 NULL',
    created_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_claim_active_item (active_item_id),
    UNIQUE KEY uk_claim_active_claimant (active_claim_key),
    KEY idx_claim_item_status (item_id, status),
    KEY idx_claim_claimant_status (claimant_id, status),
    KEY idx_claim_status_created (status, created_at),
    CONSTRAINT ck_claim_status CHECK (status IN ('PENDING', 'ACCEPTED', 'COMPLETED',
                                                 'REJECTED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_claim_invalid_reason CHECK (
        invalid_reason IS NULL
            OR invalid_reason IN ('OTHERS_ACCEPTED', 'TIMEOUT', 'ITEM_CLOSED', 'ITEM_TAKEN_DOWN')
        ),
    CONSTRAINT fk_claim_item FOREIGN KEY (item_id) REFERENCES item (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_claim_claimant FOREIGN KEY (claimant_id) REFERENCES app_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '认领单';

-- ---------------------------------------------------------------------
-- 9. handover 交接表单（当前版本，与 claim 1:1）
-- ---------------------------------------------------------------------
CREATE TABLE handover (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    claim_id      BIGINT       NOT NULL COMMENT '关联认领单，唯一',
    handover_time DATETIME     NOT NULL COMMENT '约定交接时间',
    place         VARCHAR(120) NOT NULL COMMENT '约定交接地点',
    note          VARCHAR(500) NULL COMMENT '备注',
    updated_by    BIGINT       NOT NULL COMMENT '最后修改人',
    version       INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_handover_claim (claim_id),
    CONSTRAINT fk_handover_claim FOREIGN KEY (claim_id) REFERENCES claim (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '交接表单（当前版本）';

-- ---------------------------------------------------------------------
-- 10. handover_revision 交接表单历史版本（只增不改）
-- ---------------------------------------------------------------------
CREATE TABLE handover_revision (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    handover_id   BIGINT       NOT NULL COMMENT '关联 handover.id',
    claim_id      BIGINT       NOT NULL COMMENT '冗余认领单 id，按单查历史免 join',
    revision_no   INT          NOT NULL COMMENT '版本序号，从 1 递增',
    handover_time DATETIME     NOT NULL COMMENT '该版本交接时间',
    place         VARCHAR(120) NOT NULL COMMENT '该版本交接地点',
    note          VARCHAR(500) NULL COMMENT '该版本备注',
    edited_by     BIGINT       NOT NULL COMMENT '该版本修改人',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_rev_handover_no (handover_id, revision_no),
    KEY idx_rev_claim (claim_id, revision_no),
    CONSTRAINT fk_rev_handover FOREIGN KEY (handover_id) REFERENCES handover (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '交接表单历史版本';

-- ---------------------------------------------------------------------
-- 11. audit_log 审核与操作日志（多态引用，不建外键，只增不改不删）
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    operator_id BIGINT       NULL COMMENT '操作人，定时任务为 NULL',
    action      VARCHAR(30)  NOT NULL COMMENT '动作，见 ck_audit_action',
    target_type VARCHAR(20)  NOT NULL COMMENT '目标类型：ITEM/CLAIM/USER',
    target_id   BIGINT       NOT NULL COMMENT '目标对象 id',
    reason      VARCHAR(200) NULL COMMENT '驳回/下架原因',
    detail_json JSON         NULL COMMENT '批量明细/改前改后快照，不含密码与完整手机号',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_audit_operator (operator_id, created_at),
    KEY idx_audit_target (target_type, target_id, created_at),
    CONSTRAINT ck_audit_action CHECK (action IN ('ITEM_APPROVE', 'ITEM_REJECT', 'ITEM_TAKEDOWN',
                                                 'ITEM_BATCH_APPROVE', 'ITEM_BATCH_REJECT',
                                                 'ADMIN_CREATE', 'LOGIN', 'LOGOUT')),
    CONSTRAINT ck_audit_target_type CHECK (target_type IN ('ITEM', 'CLAIM', 'USER'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '审核与操作日志';

-- ---------------------------------------------------------------------
-- 12. help_content 帮助页内容
-- ---------------------------------------------------------------------
CREATE TABLE help_content (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    section    VARCHAR(30) NOT NULL COMMENT '分区：PICKUP_FLOW/LOCATION/HOURS/FAQ',
    title      VARCHAR(80) NOT NULL COMMENT '小节标题',
    body       MEDIUMTEXT  NOT NULL COMMENT '正文，允许简单 Markdown',
    sort_order INT         NOT NULL DEFAULT 0 COMMENT '排序',
    enabled    TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '是否启用',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_help_section (section, sort_order),
    CONSTRAINT ck_help_section CHECK (section IN ('PICKUP_FLOW', 'LOCATION', 'HOURS', 'FAQ'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '帮助页内容';
