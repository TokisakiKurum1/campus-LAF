package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 审核与操作日志（audit_log）。多态引用（target_type + target_id），不建外键，只增不改不删。
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog extends BaseEntity {

    /** 操作人；定时任务写 NULL */
    @Column(name = "operator_id")
    private Long operatorId;

    /** ITEM_APPROVE / ITEM_REJECT / ITEM_TAKEDOWN / ITEM_BATCH_APPROVE / ITEM_BATCH_REJECT / ADMIN_CREATE / ADMIN_ROLE_UPDATE / LOGIN / LOGOUT */
    @Column(name = "action", nullable = false, length = 30)
    private String action;

    /** ITEM / CLAIM / USER */
    @Column(name = "target_type", nullable = false, length = 20)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "reason", length = 200)
    private String reason;

    /** 批量明细/改前改后快照；不存密码与完整手机号 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_json", columnDefinition = "json")
    private String detailJson;
}
