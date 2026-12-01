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
 * 帮助页内容（help_content）。招领点与开放时间不写死在代码里，由管理员维护。
 */
@Entity
@Table(name = "help_content")
@Getter
@Setter
@NoArgsConstructor
public class HelpContent extends BaseEntity {

    /** PICKUP_FLOW / LOCATION / HOURS / FAQ */
    @Column(name = "section", nullable = false, length = 30)
    private String section;

    @Column(name = "title", nullable = false, length = 80)
    private String title;

    /** 正文，允许简单 Markdown；库里是 MEDIUMTEXT */
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "body", nullable = false, columnDefinition = "mediumtext")
    private String body;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;
}
