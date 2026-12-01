package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 失物信息（item）—— 需求文档里的"失物信息"，不是电商的"商品"。
 */
@Entity
@Table(name = "item")
@Getter
@Setter
@NoArgsConstructor
public class Item extends BaseEntity {

    @Column(name = "publisher_id", nullable = false)
    private Long publisherId;

    /** LOST 寻物启事 / FOUND 失物招领 */
    @Column(name = "type", nullable = false, length = 10)
    private String type;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(name = "location_id", nullable = false)
    private Long locationId;

    @Column(name = "title", nullable = false, length = 80)
    private String title;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "event_time", nullable = false)
    private LocalDateTime eventTime;

    @Column(name = "contact_name", nullable = false, length = 40)
    private String contactName;

    @Column(name = "contact_phone", nullable = false, length = 20)
    private String contactPhone;

    /** PENDING_REVIEW / PUBLISHED / CLAIMING / RETURNED / REJECTED / CLOSED / TAKEN_DOWN / EXPIRED */
    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING_REVIEW";

    @Column(name = "reject_reason", length = 200)
    private String rejectReason;

    @Column(name = "close_reason", length = 200)
    private String closeReason;

    @Column(name = "version", nullable = false)
    private Integer version = 0;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "expire_at")
    private LocalDateTime expireAt;
}
