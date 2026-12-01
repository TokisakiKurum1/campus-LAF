package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 地点字典（location）。
 */
@Entity
@Table(name = "location")
@Getter
@Setter
@NoArgsConstructor
public class Location extends BaseEntity {

    @Column(name = "code", nullable = false, length = 40, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    /** 校区/片区，用于分组展示 */
    @Column(name = "campus_area", length = 40)
    private String campusArea;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;
}
