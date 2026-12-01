package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 交接表单当前版本（handover），与 claim 1:1。站内约定只用结构化表单，不做聊天。
 */
@Entity
@Table(name = "handover")
@Getter
@Setter
@NoArgsConstructor
public class Handover extends BaseEntity {

    @Column(name = "claim_id", nullable = false, unique = true)
    private Long claimId;

    @Column(name = "handover_time", nullable = false)
    private LocalDateTime handoverTime;

    @Column(name = "place", nullable = false, length = 120)
    private String place;

    @Column(name = "note", length = 500)
    private String note;

    /** 最后一次修改人 */
    @Column(name = "updated_by", nullable = false)
    private Long updatedBy;

    @Column(name = "version", nullable = false)
    private Integer version = 0;
}
