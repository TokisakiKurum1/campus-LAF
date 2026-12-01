package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 交接表单历史版本（handover_revision）。每次保存先追加一条，只增不改。
 */
@Entity
@Table(name = "handover_revision")
@Getter
@Setter
@NoArgsConstructor
public class HandoverRevision extends BaseEntity {

    @Column(name = "handover_id", nullable = false)
    private Long handoverId;

    /** 冗余认领单 id，按单查历史时免三表 join */
    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(name = "revision_no", nullable = false)
    private Integer revisionNo;

    @Column(name = "handover_time", nullable = false)
    private LocalDateTime handoverTime;

    @Column(name = "place", nullable = false, length = 120)
    private String place;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "edited_by", nullable = false)
    private Long editedBy;
}
