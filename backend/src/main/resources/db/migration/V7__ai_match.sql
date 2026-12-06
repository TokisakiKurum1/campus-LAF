-- AI 撮合结果：一条新信息发布后，与已有相反类型信息做相似度判断，命中则记录并通知双方。
-- 说明：
--   1. 只存"模型判定通过阈值"的配对，未命中的不入库，避免表膨胀；
--   2. uk_ai_match_pair 保证同一对信息只记录一次，任务重跑不会重复通知；
--   3. score 只做展示与排序，不参与业务状态流转。
CREATE TABLE ai_match (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_id         BIGINT       NOT NULL COMMENT '新发布的信息 ID',
    matched_item_id BIGINT       NOT NULL COMMENT '被匹配到的信息 ID',
    score           INT          NOT NULL COMMENT '相似度分数 0-100（模型给出）',
    reason          VARCHAR(200) NULL COMMENT '模型给出的匹配理由（已脱敏）',
    created_at      DATETIME     NOT NULL COMMENT '创建时间',
    updated_at      DATETIME     NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_match_pair (item_id, matched_item_id),
    KEY idx_ai_match_matched (matched_item_id),
    CONSTRAINT fk_ai_match_item FOREIGN KEY (item_id) REFERENCES item (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_ai_match_matched FOREIGN KEY (matched_item_id) REFERENCES item (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT ='AI 图文撮合结果';
