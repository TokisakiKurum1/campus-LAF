-- =====================================================================
-- 校园失物招领（campus-LAF）MySQL 8 初始化脚本
-- ---------------------------------------------------------------------
-- 用法（PowerShell / cmd 均可）：
--   mysql -uroot -p --default-character-set=utf8mb4 < sql/init.sql
-- 或者先建空库再用 Flyway 迁移（两种方式二选一，不要混用）：
--   CREATE DATABASE campus_laf DEFAULT CHARACTER SET utf8mb4;
--   mvn spring-boot:run -Dspring-boot.run.profiles=dev
--
-- 内容：
--   1) 建库 campus_laf（utf8mb4 / utf8mb4_0900_ai_ci）
--   2) 17 张业务表（含 ai_match）+ Flyway 版本表（结构与后端 JPA 实体一一对应）
--   3) 字典、帮助页、权限点与角色授权数据（不含演示用户与演示信息）
--   4) flyway_schema_history 标记 V1~V7 已应用，应用启动时不会重复迁移
-- 注意：
--   - 脚本含 DROP TABLE，请勿对已有生产库执行；
--   - 演示账号由 dev profile 的 DataSeeder 幂等写入，这里不插入任何用户。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `campus_laf` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `campus_laf`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `admin_grant`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admin_grant` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '被授权账号，唯一',
  `scope` varchar(30) NOT NULL COMMENT '权限范围：CONTENT_REVIEW/ACCOUNT_MANAGE/AUDIT_READ',
  `granted_by` bigint NOT NULL COMMENT '授权人（超级管理员）app_user.id',
  `granted_at` datetime NOT NULL COMMENT '授权时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_grant_user` (`user_id`),
  KEY `idx_grant_scope` (`scope`),
  CONSTRAINT `fk_grant_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `ck_grant_scope` CHECK ((`scope` in (_utf8mb4'CONTENT_REVIEW',_utf8mb4'ACCOUNT_MANAGE',_utf8mb4'AUDIT_READ')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='管理员授权';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `ai_match`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_match` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint NOT NULL COMMENT '新发布的信息 ID',
  `matched_item_id` bigint NOT NULL COMMENT '被匹配到的信息 ID',
  `score` int NOT NULL COMMENT '相似度分数 0-100（模型给出）',
  `reason` varchar(200) DEFAULT NULL COMMENT '模型给出的匹配理由（已脱敏）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_match_pair` (`item_id`,`matched_item_id`),
  KEY `idx_ai_match_matched` (`matched_item_id`),
  CONSTRAINT `fk_ai_match_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_ai_match_matched` FOREIGN KEY (`matched_item_id`) REFERENCES `item` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 图文撮合结果';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `app_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `app_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_no` varchar(32) NOT NULL COMMENT '学号，登录账号',
  `password_hash` varchar(100) NOT NULL COMMENT 'BCrypt 哈希，不存明文',
  `nickname` varchar(40) NOT NULL COMMENT '展示昵称',
  `role` varchar(20) NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT/ADMIN/SUPER_ADMIN',
  `phone` varchar(20) DEFAULT NULL COMMENT '本人联系方式，接口层脱敏',
  `avatar_url` varchar(500) DEFAULT NULL COMMENT '头像地址',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED',
  `verified_at` datetime DEFAULT NULL COMMENT '完成学校统一认证的时间，NULL 表示未绑定',
  `last_login_at` datetime DEFAULT NULL COMMENT '最近登录时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_student_no` (`student_no`),
  KEY `idx_user_role` (`role`),
  KEY `idx_user_status` (`status`),
  CONSTRAINT `ck_user_role` CHECK ((`role` in (_utf8mb4'STUDENT',_utf8mb4'ADMIN',_utf8mb4'SUPER_ADMIN'))),
  CONSTRAINT `ck_user_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'DISABLED')))
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `attachment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_type` varchar(10) DEFAULT NULL COMMENT '归属类型：ITEM/CLAIM，未绑定为 NULL',
  `owner_id` bigint DEFAULT NULL COMMENT '对应 item.id / claim.id',
  `url` varchar(500) NOT NULL COMMENT '存储路径或 CDN 地址',
  `mime_type` varchar(60) NOT NULL COMMENT '仅 image/jpeg、image/png、image/webp',
  `file_size` int NOT NULL COMMENT '字节数，≤ 5MB',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '单帖内顺序',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_attachment_owner` (`owner_type`,`owner_id`,`sort_order`),
  CONSTRAINT `ck_attachment_owner_pair` CHECK ((((`owner_type` is null) and (`owner_id` is null)) or ((`owner_type` is not null) and (`owner_id` is not null)))),
  CONSTRAINT `ck_attachment_owner_type` CHECK (((`owner_type` is null) or (`owner_type` in (_utf8mb4'ITEM',_utf8mb4'CLAIM'))))
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='图片附件';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `audit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人，定时任务为 NULL',
  `action` varchar(30) NOT NULL COMMENT '动作，见 ck_audit_action',
  `target_type` varchar(20) NOT NULL COMMENT '目标类型：ITEM/CLAIM/USER',
  `target_id` bigint NOT NULL COMMENT '目标对象 id',
  `reason` varchar(200) DEFAULT NULL COMMENT '驳回/下架原因',
  `detail_json` json DEFAULT NULL COMMENT '批量明细/改前改后快照，不含密码与完整手机号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_audit_operator` (`operator_id`,`created_at`),
  KEY `idx_audit_target` (`target_type`,`target_id`,`created_at`),
  CONSTRAINT `ck_audit_action` CHECK ((`action` in (_utf8mb4'ITEM_APPROVE',_utf8mb4'ITEM_REJECT',_utf8mb4'ITEM_TAKEDOWN',_utf8mb4'ITEM_BATCH_APPROVE',_utf8mb4'ITEM_BATCH_REJECT',_utf8mb4'ADMIN_CREATE',_utf8mb4'ADMIN_ROLE_UPDATE',_utf8mb4'LOGIN',_utf8mb4'LOGOUT'))),
  CONSTRAINT `ck_audit_target_type` CHECK ((`target_type` in (_utf8mb4'ITEM',_utf8mb4'CLAIM',_utf8mb4'USER')))
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审核与操作日志';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `category`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` varchar(30) NOT NULL COMMENT '英文编码，接口按 code 传参',
  `name` varchar(40) NOT NULL COMMENT '中文名',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序，越小越靠前',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_code` (`code`),
  KEY `idx_category_enabled` (`enabled`,`sort_order`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='分类字典';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `claim`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `claim` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint NOT NULL COMMENT '被认领的失物信息',
  `claimant_id` bigint NOT NULL COMMENT '申请人 app_user.id',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态，见 ck_claim_status',
  `feature_desc` varchar(500) NOT NULL COMMENT '独有特征，仅发布者与管理员可见',
  `reject_reason` varchar(200) DEFAULT NULL COMMENT '被拒原因',
  `cancel_reason` varchar(200) DEFAULT NULL COMMENT '取消原因',
  `invalid_reason` varchar(50) DEFAULT NULL COMMENT '失效原因：OTHERS_ACCEPTED/TIMEOUT/ITEM_CLOSED/ITEM_TAKEN_DOWN',
  `expire_at` datetime DEFAULT NULL COMMENT '处理时限，创建时 +48h',
  `accepted_at` datetime DEFAULT NULL COMMENT '接受时间',
  `publisher_confirmed_at` datetime DEFAULT NULL COMMENT '发布者确认时间',
  `claimant_confirmed_at` datetime DEFAULT NULL COMMENT '申请人确认时间',
  `completed_at` datetime DEFAULT NULL COMMENT '完成时间',
  `auto_completed` tinyint(1) NOT NULL DEFAULT '0' COMMENT '1 表示 48h 超时自动完成',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `active_item_id` bigint GENERATED ALWAYS AS ((case when (`status` in (_utf8mb4'ACCEPTED',_utf8mb4'COMPLETED')) then `item_id` else NULL end)) VIRTUAL COMMENT '生成列：已接受/已完成时等于 item_id，否则 NULL',
  `active_claim_key` varchar(64) GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then concat(`item_id`,_utf8mb4'#',`claimant_id`) else NULL end)) VIRTUAL COMMENT '生成列：待处理时记录 item#claimant，否则 NULL',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_claim_active_item` (`active_item_id`),
  UNIQUE KEY `uk_claim_active_claimant` (`active_claim_key`),
  KEY `idx_claim_item_status` (`item_id`,`status`),
  KEY `idx_claim_claimant_status` (`claimant_id`,`status`),
  KEY `idx_claim_status_created` (`status`,`created_at`),
  CONSTRAINT `fk_claim_claimant` FOREIGN KEY (`claimant_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_claim_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `ck_claim_invalid_reason` CHECK (((`invalid_reason` is null) or (`invalid_reason` in (_utf8mb4'OTHERS_ACCEPTED',_utf8mb4'TIMEOUT',_utf8mb4'ITEM_CLOSED',_utf8mb4'ITEM_TAKEN_DOWN')))),
  CONSTRAINT `ck_claim_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'ACCEPTED',_utf8mb4'COMPLETED',_utf8mb4'REJECTED',_utf8mb4'CANCELLED',_utf8mb4'EXPIRED')))
) ENGINE=InnoDB AUTO_INCREMENT=30 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='认领单';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `claim_review`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `claim_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `claim_id` bigint NOT NULL COMMENT '关联认领单，一条认领单只能评价一次',
  `item_id` bigint NOT NULL COMMENT '关联信息（冗余，便于按信息追溯）',
  `reviewer_id` bigint NOT NULL COMMENT '评价人（认领单申请人）',
  `reviewee_id` bigint NOT NULL COMMENT '被评价人（信息发布者）',
  `rating` int NOT NULL COMMENT '评分 1~5 的整数',
  `content` varchar(200) DEFAULT NULL COMMENT '评价内容，不超过 200 字，可为空',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_claim_review_claim` (`claim_id`),
  KEY `idx_claim_review_reviewee` (`reviewee_id`,`created_at`),
  KEY `fk_claim_review_item` (`item_id`),
  KEY `fk_claim_review_reviewer` (`reviewer_id`),
  CONSTRAINT `fk_claim_review_claim` FOREIGN KEY (`claim_id`) REFERENCES `claim` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_claim_review_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_claim_review_reviewee` FOREIGN KEY (`reviewee_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_claim_review_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `ck_claim_review_rating` CHECK ((`rating` between 1 and 5))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='交接评价';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `flyway_schema_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) DEFAULT NULL,
  `description` varchar(200) NOT NULL,
  `type` varchar(20) NOT NULL,
  `script` varchar(1000) NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `handover`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `handover` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `claim_id` bigint NOT NULL COMMENT '关联认领单，唯一',
  `handover_time` datetime NOT NULL COMMENT '约定交接时间',
  `place` varchar(120) NOT NULL COMMENT '约定交接地点',
  `note` varchar(500) DEFAULT NULL COMMENT '备注',
  `updated_by` bigint NOT NULL COMMENT '最后修改人',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_handover_claim` (`claim_id`),
  CONSTRAINT `fk_handover_claim` FOREIGN KEY (`claim_id`) REFERENCES `claim` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='交接表单（当前版本）';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `handover_revision`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `handover_revision` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `handover_id` bigint NOT NULL COMMENT '关联 handover.id',
  `claim_id` bigint NOT NULL COMMENT '冗余认领单 id，按单查历史免 join',
  `revision_no` int NOT NULL COMMENT '版本序号，从 1 递增',
  `handover_time` datetime NOT NULL COMMENT '该版本交接时间',
  `place` varchar(120) NOT NULL COMMENT '该版本交接地点',
  `note` varchar(500) DEFAULT NULL COMMENT '该版本备注',
  `edited_by` bigint NOT NULL COMMENT '该版本修改人',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rev_handover_no` (`handover_id`,`revision_no`),
  KEY `idx_rev_claim` (`claim_id`,`revision_no`),
  CONSTRAINT `fk_rev_handover` FOREIGN KEY (`handover_id`) REFERENCES `handover` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='交接表单历史版本';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `help_content`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `help_content` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `section` varchar(30) NOT NULL COMMENT '分区：PICKUP_FLOW/LOCATION/HOURS/FAQ',
  `title` varchar(80) NOT NULL COMMENT '小节标题',
  `body` mediumtext NOT NULL COMMENT '正文，允许简单 Markdown',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_help_section` (`section`,`sort_order`),
  CONSTRAINT `ck_help_section` CHECK ((`section` in (_utf8mb4'PICKUP_FLOW',_utf8mb4'LOCATION',_utf8mb4'HOURS',_utf8mb4'FAQ')))
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帮助页内容';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `publisher_id` bigint NOT NULL COMMENT '发布者 app_user.id',
  `type` varchar(10) NOT NULL COMMENT '类型：LOST 寻物启事 / FOUND 失物招领',
  `category_id` bigint NOT NULL COMMENT '分类 category.id',
  `location_id` bigint NOT NULL COMMENT '地点 location.id',
  `title` varchar(80) NOT NULL COMMENT '标题',
  `description` varchar(1000) NOT NULL COMMENT '描述，公开可检索',
  `event_time` datetime NOT NULL COMMENT '丢失/拾获发生时间',
  `contact_name` varchar(40) NOT NULL COMMENT '联系人称呼',
  `contact_phone` varchar(20) NOT NULL COMMENT '联系方式，认领接受后对双方明文展示',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING_REVIEW' COMMENT '状态，见 ck_item_status',
  `reject_reason` varchar(200) DEFAULT NULL COMMENT '驳回原因',
  `close_reason` varchar(200) DEFAULT NULL COMMENT '关闭/下架原因',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `published_at` datetime DEFAULT NULL COMMENT '审核通过时间，列表排序用',
  `expire_at` datetime DEFAULT NULL COMMENT '过期时间，发布后 30 天',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_status_created` (`status`,`published_at`),
  KEY `idx_item_category` (`category_id`),
  KEY `idx_item_type_status` (`type`,`status`),
  KEY `idx_item_location` (`location_id`),
  KEY `idx_item_publisher` (`publisher_id`,`status`),
  KEY `idx_item_expire` (`status`,`expire_at`),
  CONSTRAINT `fk_item_category` FOREIGN KEY (`category_id`) REFERENCES `category` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_item_location` FOREIGN KEY (`location_id`) REFERENCES `location` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_item_publisher` FOREIGN KEY (`publisher_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `ck_item_status` CHECK ((`status` in (_utf8mb4'PENDING_REVIEW',_utf8mb4'PUBLISHED',_utf8mb4'CLAIMING',_utf8mb4'RETURNED',_utf8mb4'REJECTED',_utf8mb4'CLOSED',_utf8mb4'TAKEN_DOWN',_utf8mb4'EXPIRED'))),
  CONSTRAINT `ck_item_type` CHECK ((`type` in (_utf8mb4'LOST',_utf8mb4'FOUND')))
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='失物信息';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `location`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `location` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` varchar(40) NOT NULL COMMENT '英文编码',
  `name` varchar(80) NOT NULL COMMENT '中文名',
  `campus_area` varchar(40) DEFAULT NULL COMMENT '校区/片区',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_location_code` (`code`),
  KEY `idx_location_enabled` (`enabled`,`sort_order`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='地点字典';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recipient_id` bigint NOT NULL COMMENT '接收人（app_user.id）',
  `type` varchar(30) NOT NULL COMMENT '消息类型：CLAIM_ACCEPTED / CLAIM_REJECTED / CLAIM_COMPLETED / SYSTEM',
  `title` varchar(80) NOT NULL COMMENT '标题',
  `body` varchar(300) NOT NULL COMMENT '正文',
  `ref_type` varchar(20) DEFAULT NULL COMMENT '关联对象类型：CLAIM / ITEM',
  `ref_id` bigint DEFAULT NULL COMMENT '关联对象 ID',
  `read_at` datetime DEFAULT NULL COMMENT '已读时间，NULL 表示未读',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_message_recipient` (`recipient_id`,`read_at`,`created_at`),
  CONSTRAINT `fk_message_recipient` FOREIGN KEY (`recipient_id`) REFERENCES `app_user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `ck_message_type` CHECK ((`type` in (_utf8mb4'CLAIM_ACCEPTED',_utf8mb4'CLAIM_REJECTED',_utf8mb4'CLAIM_CANCELLED',_utf8mb4'CLAIM_COMPLETED',_utf8mb4'SYSTEM')))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` varchar(64) NOT NULL COMMENT '权限点，格式 模块:动作，如 item:create',
  `module` varchar(32) NOT NULL COMMENT '模块：auth/item/dict/help/upload/claim/handover/review/admin/audit',
  `action` varchar(48) NOT NULL COMMENT '动作：login/create/read-own/...',
  `name` varchar(80) NOT NULL COMMENT '中文名称',
  `description` varchar(255) DEFAULT NULL COMMENT '一句话说明，对应文档第 1 节',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permission_code` (`code`),
  KEY `idx_permission_module` (`module`),
  CONSTRAINT `ck_permission_code` CHECK ((`code` like _utf8mb4'%:%'))
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限点定义';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `role_permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role` varchar(20) NOT NULL COMMENT '角色：GUEST/STUDENT/ADMIN/SUPER_ADMIN',
  `permission_id` bigint NOT NULL COMMENT '关联 permission.id',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role`,`permission_id`),
  KEY `idx_rp_permission` (`permission_id`),
  CONSTRAINT `fk_rp_permission` FOREIGN KEY (`permission_id`) REFERENCES `permission` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `ck_rp_role` CHECK ((`role` in (_utf8mb4'GUEST',_utf8mb4'STUDENT',_utf8mb4'ADMIN',_utf8mb4'SUPER_ADMIN')))
) ENGINE=InnoDB AUTO_INCREMENT=65 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色授权（角色 × 权限点）';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `student_verification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `student_verification` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '关联 app_user.id，唯一',
  `student_no` varchar(32) NOT NULL COMMENT '认证通过的学号，唯一',
  `real_name` varchar(40) DEFAULT NULL COMMENT '统一认证返回的姓名，仅管理员可见',
  `college` varchar(80) DEFAULT NULL COMMENT '院系',
  `source` varchar(20) NOT NULL DEFAULT 'UNIFIED' COMMENT '认证来源：UNIFIED',
  `verified_at` datetime NOT NULL COMMENT '认证成功时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sv_user` (`user_id`),
  UNIQUE KEY `uk_sv_student_no` (`student_no`),
  CONSTRAINT `fk_sv_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `ck_sv_source` CHECK ((`source` = _utf8mb4'UNIFIED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生认证绑定';
/*!40101 SET character_set_client = @saved_cs_client */;

-- ---------- 字典、权限与 Flyway 版本 ----------
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

LOCK TABLES `category` WRITE;
/*!40000 ALTER TABLE `category` DISABLE KEYS */;
INSERT INTO `category` (`id`, `code`, `name`, `sort_order`, `enabled`, `created_at`, `updated_at`) VALUES (1,'CARD','证件卡片',10,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(2,'ELECTRONICS','电子设备',20,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(3,'BOOK','书籍资料',30,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(4,'KEY','钥匙',40,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(5,'CLOTHING','衣物',50,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(6,'DAILY','生活用品',60,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(7,'OTHER','其他',90,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(8,'SPORTS','运动器材',70,1,'2026-12-01 21:14:03','2026-12-01 21:14:03'),(9,'UMBRELLA','雨具',80,1,'2026-12-01 21:14:03','2026-12-01 21:14:03'),(10,'JEWELRY','饰品',90,1,'2026-12-01 21:14:03','2026-12-01 21:14:03');
/*!40000 ALTER TABLE `category` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `location` WRITE;
/*!40000 ALTER TABLE `location` DISABLE KEYS */;
INSERT INTO `location` (`id`, `code`, `name`, `campus_area`, `sort_order`, `enabled`, `created_at`, `updated_at`) VALUES (1,'LIBRARY_1F','图书馆一楼服务台','教学区',10,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(2,'CANTEEN_1','第一食堂','生活区',20,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(3,'TEACHING_B','教学楼 B 座','教学区',30,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(4,'GYM','体育馆','运动区',40,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(5,'DORM_3','3 号宿舍楼','生活区',50,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(6,'ADMIN_HALL','行政楼大厅','行政区',60,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(7,'PLAYGROUND','操场','运动区',70,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(8,'OTHER','其他地点','其他',90,1,'2026-12-01 21:13:59','2026-12-01 21:13:59');
/*!40000 ALTER TABLE `location` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `help_content` WRITE;
/*!40000 ALTER TABLE `help_content` DISABLE KEYS */;
INSERT INTO `help_content` (`id`, `section`, `title`, `body`, `sort_order`, `enabled`, `created_at`, `updated_at`) VALUES (1,'PICKUP_FLOW','线下领取流程','1. 在详情页提交认领申请，填写只有失主才知道的独有特征；\n2. 等待发布者处理，48 小时内未处理会自动失效；\n3. 被接受后双方约定交接时间与地点；\n4. 线下当面核对物品，双方在系统内点击“已交接”完成闭环。',10,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(2,'LOCATION','招领点位置','图书馆一楼服务台：进馆后右转，服务台左侧设有失物暂存柜。\n行政楼大厅：一层东侧 103 室门口。',20,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(3,'HOURS','开放时间','图书馆服务台：周一至周五 08:30–21:00，周末 09:00–17:00。\n行政楼 103 室：周一至周五 09:00–17:00（节假日除外）。',30,1,'2026-12-01 21:13:59','2026-12-01 21:13:59'),(4,'FAQ','常见问题','Q：发布后多久能看到？\nA：所有信息先审后发，通常 24 小时内完成审核。\n\nQ：联系方式会公开吗？\nA：不会。只有认领单被接受后，双方才能看到完整联系方式。',40,1,'2026-12-01 21:13:59','2026-12-01 21:13:59');
/*!40000 ALTER TABLE `help_content` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `permission` WRITE;
/*!40000 ALTER TABLE `permission` DISABLE KEYS */;
INSERT INTO `permission` (`id`, `code`, `module`, `action`, `name`, `description`, `sort_order`, `created_at`, `updated_at`) VALUES (1,'auth:login','auth','login','提交登录','提交学号与口令换取 JWT，首次登录即完成本校身份绑定',10,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(2,'auth:logout','auth','logout','退出登录','记录一条退出日志并让前端丢弃令牌（服务端无状态）',20,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(3,'auth:me','auth','me','读取本人资料','读取当前登录人的 id、昵称、角色与认证状态',30,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(4,'item:read-public','item','read-public','浏览公开信息','浏览与检索\"已公开/认领中\"的信息列表，支持关键词与多条件筛选',40,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(5,'item:read-detail','item','read-detail','查看公开详情','查看\"已公开/认领中\"信息的详情（联系方式为脱敏值）',50,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(6,'dict:read','dict','read','读取字典','读取分类与校园地点字典，供筛选与发布表单使用',60,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(7,'help:read','help','read','读取使用说明','读取使用说明、线下领取流程、招领点位置与开放时间',70,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(8,'item:create','item','create','发布信息','发布失物招领或寻物启事，创建后进入\"待审核\"',80,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(9,'item:read-own','item','read-own','查看本人发布','查看自己发布的全部信息（含待审核、被驳回原因），不受\"仅已公开\"限制',90,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(10,'item:update-own','item','update-own','编辑本人信息','编辑自己发布的信息；公开字段变更会重新进入待审核',100,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(11,'item:close-own','item','close-own','下架本人信息','主动下架自己发布的信息（已公开 → 已关闭）',110,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(12,'item:resubmit-own','item','resubmit-own','重新提交审核','把被驳回的自己的信息重新提交审核',120,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(13,'item:duplicate-own','item','duplicate-own','复制重发','复制自己的一条信息为新草稿并重新走审核',130,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(14,'item:renew-own','item','renew-own','续期','为临近过期的信息延长有效期，重新计算 30 天',140,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(15,'upload:image','upload','image','上传图片','上传单张不超过 5MB 的图片，单帖最多 10 张',150,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(16,'claim:create','claim','create','发起认领','对一条信息提交认领单，附独有特征与凭证',160,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(17,'claim:list-received','claim','list-received','查看收到的认领','查看自己发布的信息下收到的全部认领单',170,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(18,'claim:list-mine','claim','list-mine','查看我的认领','查看自己作为申请人提交的全部认领单',180,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(19,'claim:read','claim','read','查看认领详情','查看认领单详情；被接受后可见对方完整联系方式',190,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(20,'claim:accept','claim','accept','接受认领','接受一条认领单，同信息其余待处理认领单随之失效',200,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(21,'claim:reject','claim','reject','拒绝认领','拒绝一条认领单并填写原因',210,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(22,'claim:withdraw','claim','withdraw','撤回认领','撤回自己提交的待处理认领单',220,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(23,'claim:cancel','claim','cancel','取消认领','交接完成前取消已被接受的认领单',230,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(24,'claim:confirm','claim','confirm','确认完成','交接后双方各自点击确认，认领单流转到\"已完成\"',240,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(25,'handover:write','handover','write','填写交接表单','填写交接时间、地点与备注；每次保存追加一个历史版本',250,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(26,'handover:read','handover','read','查看交接表单','查看当前生效的交接表单内容',260,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(27,'handover:read-history','handover','read-history','查看交接历史','按时间倒序查看交接表单的全部历史版本',270,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(28,'review:list','review','list','查看待审核列表','按状态与时间筛选待审核的信息',280,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(29,'review:approve','review','approve','通过审核','通过一条待审核信息并使其公开',290,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(30,'review:reject','review','reject','驳回审核','驳回一条待审核信息并填写原因',300,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(31,'review:batch','review','batch','批量审核','对最多 50 条信息批量通过或驳回',310,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(32,'item:takedown','item','takedown','下架信息','对已公开信息执行下架并记录原因',320,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(33,'item:read-full','item','read-full','查看信息全量','在管理端查看含完整联系方式的详情',330,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(34,'admin:create','admin','create','新增管理员','新增管理员账号并授予内容审核或账号管理范围',340,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(35,'admin:list','admin','list','查看管理员名单','查看全部管理员及其授权范围',350,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(36,'audit:read','audit','read','查看操作日志','按操作人、对象与时间检索审计日志',360,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(37,'evaluation:create','evaluation','create','评价交接','对已完成的认领单评价发布者：1~5 分 + 不超过 200 字，一条认领单只能评价一次',250,'2026-12-01 23:00:50','2026-12-01 23:00:50');
/*!40000 ALTER TABLE `permission` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `role_permission` WRITE;
/*!40000 ALTER TABLE `role_permission` DISABLE KEYS */;
INSERT INTO `role_permission` (`id`, `role`, `permission_id`, `created_at`, `updated_at`) VALUES (1,'GUEST',1,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(2,'GUEST',4,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(3,'GUEST',5,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(4,'GUEST',6,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(5,'GUEST',7,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(6,'STUDENT',1,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(7,'STUDENT',2,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(8,'STUDENT',3,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(9,'STUDENT',4,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(10,'STUDENT',5,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(11,'STUDENT',6,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(12,'STUDENT',7,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(13,'STUDENT',8,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(14,'STUDENT',9,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(15,'STUDENT',10,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(16,'STUDENT',11,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(17,'STUDENT',12,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(18,'STUDENT',13,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(19,'STUDENT',14,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(20,'STUDENT',15,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(21,'STUDENT',16,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(22,'STUDENT',17,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(23,'STUDENT',18,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(24,'STUDENT',19,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(25,'STUDENT',20,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(26,'STUDENT',21,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(27,'STUDENT',22,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(28,'STUDENT',23,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(29,'STUDENT',24,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(30,'STUDENT',25,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(31,'STUDENT',26,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(32,'STUDENT',27,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(33,'ADMIN',1,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(34,'ADMIN',2,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(35,'ADMIN',3,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(36,'ADMIN',4,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(37,'ADMIN',5,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(38,'ADMIN',6,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(39,'ADMIN',7,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(40,'ADMIN',28,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(41,'ADMIN',29,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(42,'ADMIN',30,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(43,'ADMIN',31,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(44,'ADMIN',32,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(45,'ADMIN',33,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(46,'SUPER_ADMIN',1,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(47,'SUPER_ADMIN',2,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(48,'SUPER_ADMIN',3,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(49,'SUPER_ADMIN',4,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(50,'SUPER_ADMIN',5,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(51,'SUPER_ADMIN',6,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(52,'SUPER_ADMIN',7,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(53,'SUPER_ADMIN',28,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(54,'SUPER_ADMIN',29,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(55,'SUPER_ADMIN',30,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(56,'SUPER_ADMIN',31,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(57,'SUPER_ADMIN',32,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(58,'SUPER_ADMIN',33,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(59,'SUPER_ADMIN',34,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(60,'SUPER_ADMIN',35,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(61,'SUPER_ADMIN',36,'2026-12-01 21:29:04','2026-12-01 21:29:04'),(62,'ADMIN',19,'2026-12-01 22:50:15','2026-12-01 22:50:15'),(63,'SUPER_ADMIN',19,'2026-12-01 22:50:15','2026-12-01 22:50:15'),(64,'STUDENT',37,'2026-12-01 23:00:50','2026-12-01 23:00:50');
/*!40000 ALTER TABLE `role_permission` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `flyway_schema_history` WRITE;
/*!40000 ALTER TABLE `flyway_schema_history` DISABLE KEYS */;
INSERT INTO `flyway_schema_history` (`installed_rank`, `version`, `description`, `type`, `script`, `checksum`, `installed_by`, `installed_on`, `execution_time`, `success`) VALUES (1,'1','init','SQL','V1__init.sql',778116129,'root','2026-12-01 13:13:59',406,1),(2,'2','seed dict','SQL','V2__seed_dict.sql',987264200,'root','2026-12-01 13:13:59',8,1),(3,'3','permission','SQL','V3__permission.sql',75724303,'root','2026-12-01 13:28:59',64,1),(4,'4','claim review','SQL','V4__claim_review.sql',1949426078,'root','2026-12-01 15:00:45',57,1),(5,'5','audit action role update','SQL','V5__audit_action_role_update.sql',1077916,'root','2026-12-02 10:56:22',75,1),(6,'6','message','SQL','V6__message.sql',1237467095,'root','2026-12-05 18:25:41',70,1),(7,'7','ai match','SQL','V7__ai_match.sql',-1249977813,'root','2026-12-06 09:59:35',89,1);
/*!40000 ALTER TABLE `flyway_schema_history` ENABLE KEYS */;
UNLOCK TABLES;

SET FOREIGN_KEY_CHECKS = 1;

-- 自检：执行后可直接跑这几条确认
-- SELECT COUNT(*) AS tables_cnt FROM information_schema.tables WHERE table_schema = 'campus_laf';
-- SELECT COUNT(*) AS permission_cnt FROM permission;
-- SELECT role, COUNT(*) FROM role_permission GROUP BY role ORDER BY role;
-- SELECT version, success FROM flyway_schema_history ORDER BY installed_rank;
