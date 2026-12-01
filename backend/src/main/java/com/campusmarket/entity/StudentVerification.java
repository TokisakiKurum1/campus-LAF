package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 学生认证绑定（student_verification），与 app_user 1:1。
 */
@Entity
@Table(name = "student_verification")
@Getter
@Setter
@NoArgsConstructor
public class StudentVerification extends BaseEntity {

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "student_no", nullable = false, length = 32, unique = true)
    private String studentNo;

    /** 统一认证返回的姓名，仅管理员可见 */
    @Column(name = "real_name", length = 40)
    private String realName;

    @Column(name = "college", length = 80)
    private String college;

    /** UNIFIED（预留 CAMPUS_EMAIL，届时扩 CHECK 列表） */
    @Column(name = "source", nullable = false, length = 20)
    private String source = "UNIFIED";

    @Column(name = "verified_at", nullable = false)
    private LocalDateTime verifiedAt;
}
