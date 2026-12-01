-- ============================================================
--  campus-LAF 校园失物招领平台 · 数据库结构
--  MySQL 8.0 / utf8mb4
--  执行：mysql -uroot -p123456 < db/schema.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS campus_laf
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE campus_laf;

DROP TABLE IF EXISTS lost_item;

CREATE TABLE lost_item (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title         VARCHAR(80)  NOT NULL COMMENT '物品名称',
    type          VARCHAR(20)  NOT NULL COMMENT 'LOST=寻物启事 / FOUND=失物招领',
    category      VARCHAR(20)  NOT NULL COMMENT '物品分类',
    description   VARCHAR(500) NOT NULL COMMENT '详细描述',
    location      VARCHAR(120) NOT NULL COMMENT '丢失/拾获地点',
    event_time    DATETIME     NOT NULL COMMENT '丢失/拾获时间',
    contact_name  VARCHAR(40)  NOT NULL COMMENT '联系人',
    contact_phone VARCHAR(20)  NOT NULL COMMENT '联系电话',
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/CLAIMED/CLOSED',
    image_url     VARCHAR(500) NULL COMMENT '物品图片',
    created_at    DATETIME     NOT NULL COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_item_type (type),
    KEY idx_item_status (status),
    KEY idx_item_category (category),
    KEY idx_item_created (created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='失物招领信息';
