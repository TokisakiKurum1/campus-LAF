-- =====================================================================
-- V4__claim_review.sql  交接评价（v1.2 追加，1 张表）
-- 依据：docs/01-需求.md S-10「交接完成后可评价」与 docs/06-数据模型.md
-- 说明：一条认领单最多一条评价，用 claim_id 唯一索引兜底；
--       评价对象固定为信息发布者（申请人评价发布者），由服务层写入。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 15. claim_review 交接评价
-- ---------------------------------------------------------------------
CREATE TABLE claim_review (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    claim_id    BIGINT       NOT NULL COMMENT '关联认领单，一条认领单只能评价一次',
    item_id     BIGINT       NOT NULL COMMENT '关联信息（冗余，便于按信息追溯）',
    reviewer_id BIGINT       NOT NULL COMMENT '评价人（认领单申请人）',
    reviewee_id BIGINT       NOT NULL COMMENT '被评价人（信息发布者）',
    rating      INT          NOT NULL COMMENT '评分 1~5 的整数',
    content     VARCHAR(200) NULL COMMENT '评价内容，不超过 200 字，可为空',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_claim_review_claim (claim_id),
    KEY idx_claim_review_reviewee (reviewee_id, created_at),
    CONSTRAINT ck_claim_review_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT fk_claim_review_claim FOREIGN KEY (claim_id) REFERENCES claim (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_claim_review_item FOREIGN KEY (item_id) REFERENCES item (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_claim_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES app_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_claim_review_reviewee FOREIGN KEY (reviewee_id) REFERENCES app_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '交接评价';
