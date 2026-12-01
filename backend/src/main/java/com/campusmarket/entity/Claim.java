package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 认领单（claim）—— 需求文档里的"认领单"，不是电商的"订单"。
 *
 * <p>库里还有两个虚拟生成列（active_item_id / active_claim_key）与唯一索引，
 * 用于数据库层兜底"一条信息最多一条已接受认领单"与"同一人同时只有一条申请"。
 * 生成列由 MySQL 自动维护，应用不写入，故这里不映射。</p>
 */
@Entity
@Table(name = "claim")
@Getter
@Setter
@NoArgsConstructor
public class Claim extends BaseEntity {

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "claimant_id", nullable = false)
    private Long claimantId;

    /** PENDING / ACCEPTED / COMPLETED / REJECTED / CANCELLED / EXPIRED */
    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING";

    /** 独有特征（核验用），仅发布者与管理员可见，不进入公开接口 */
    @Column(name = "feature_desc", nullable = false, length = 500)
    private String featureDesc;

    @Column(name = "reject_reason", length = 200)
    private String rejectReason;

    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    /** OTHERS_ACCEPTED / TIMEOUT / ITEM_CLOSED / ITEM_TAKEN_DOWN */
    @Column(name = "invalid_reason", length = 50)
    private String invalidReason;

    @Column(name = "expire_at")
    private LocalDateTime expireAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "publisher_confirmed_at")
    private LocalDateTime publisherConfirmedAt;

    @Column(name = "claimant_confirmed_at")
    private LocalDateTime claimantConfirmedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** 1 表示 48h 超时由定时任务自动完成 */
    @Column(name = "auto_completed", nullable = false)
    private boolean autoCompleted = false;

    @Column(name = "version", nullable = false)
    private Integer version = 0;
}
