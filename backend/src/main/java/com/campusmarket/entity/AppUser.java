package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 用户（app_user）。账号即学号；密码只存 BCrypt 哈希。
 */
@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class AppUser extends BaseEntity {

    @Column(name = "student_no", nullable = false, length = 32, unique = true)
    private String studentNo;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "nickname", nullable = false, length = 40)
    private String nickname;

    /** STUDENT / ADMIN / SUPER_ADMIN */
    @Column(name = "role", nullable = false, length = 20)
    private String role = "STUDENT";

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    /** ACTIVE / DISABLED */
    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    /** 完成学校统一认证的时间；NULL 表示未绑定，发布与认领会被拦截 */
    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;
}
