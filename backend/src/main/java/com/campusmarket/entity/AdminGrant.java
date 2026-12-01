package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 管理员授权（admin_grant），与 app_user 1:1。
 *
 * <p>role 决定身份，scope 决定能做什么；两者不一致时以更严的为准。</p>
 */
@Entity
@Table(name = "admin_grant")
@Getter
@Setter
@NoArgsConstructor
public class AdminGrant extends BaseEntity {

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    /** CONTENT_REVIEW / ACCOUNT_MANAGE / AUDIT_READ */
    @Column(name = "scope", nullable = false, length = 30)
    private String scope;

    /** 授权人（超级管理员）app_user.id */
    @Column(name = "granted_by", nullable = false)
    private Long grantedBy;

    @Column(name = "granted_at", nullable = false)
    private LocalDateTime grantedAt;
}
