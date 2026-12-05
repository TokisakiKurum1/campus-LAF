package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 站内消息（message）。
 *
 * <p>由系统在认领状态变化时写入，接收人只能看到发给自己的消息；不做双向聊天（Q8 已明确）。</p>
 */
@Entity
@Table(name = "message")
@Getter
@Setter
@NoArgsConstructor
public class Message extends BaseEntity {

    /** 接收人 app_user.id */
    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    /** CLAIM_ACCEPTED / CLAIM_REJECTED / CLAIM_COMPLETED / SYSTEM */
    @Column(name = "type", nullable = false, length = 30)
    private String type;

    @Column(name = "title", nullable = false, length = 80)
    private String title;

    @Column(name = "body", nullable = false, length = 300)
    private String body;

    /** CLAIM / ITEM */
    @Column(name = "ref_type", length = 20)
    private String refType;

    @Column(name = "ref_id")
    private Long refId;

    /** 已读时间，NULL 表示未读 */
    @Column(name = "read_at")
    private LocalDateTime readAt;
}
