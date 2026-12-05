-- 站内消息：认领被接受/拒绝、交接完成等系统通知
CREATE TABLE message (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    recipient_id BIGINT       NOT NULL COMMENT '接收人（app_user.id）',
    type         VARCHAR(30)  NOT NULL COMMENT '消息类型：CLAIM_ACCEPTED / CLAIM_REJECTED / CLAIM_COMPLETED / SYSTEM',
    title        VARCHAR(80)  NOT NULL COMMENT '标题',
    body         VARCHAR(300) NOT NULL COMMENT '正文',
    ref_type     VARCHAR(20)  DEFAULT NULL COMMENT '关联对象类型：CLAIM / ITEM',
    ref_id       BIGINT       DEFAULT NULL COMMENT '关联对象 ID',
    read_at      DATETIME     DEFAULT NULL COMMENT '已读时间，NULL 表示未读',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_message_recipient (recipient_id, read_at, created_at),
    CONSTRAINT fk_message_recipient FOREIGN KEY (recipient_id) REFERENCES app_user (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT ck_message_type CHECK (type IN ('CLAIM_ACCEPTED', 'CLAIM_REJECTED', 'CLAIM_CANCELLED', 'CLAIM_COMPLETED', 'SYSTEM'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '站内消息';
