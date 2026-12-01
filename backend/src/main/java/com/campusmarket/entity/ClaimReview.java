package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 交接评价：认领单完成后，申请人对发布者的评分与文字评价。
 *
 * <p>一条认领单最多一条评价（库表 {@code uk_claim_review_claim}），
 * 评价人恒为申请人、被评价人恒为发布者，服务层负责写入。</p>
 */
@Entity
@Table(name = "claim_review")
@Getter
@Setter
@NoArgsConstructor
public class ClaimReview extends BaseEntity {

    @Column(name = "claim_id", nullable = false, unique = true)
    private Long claimId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "reviewee_id", nullable = false)
    private Long revieweeId;

    /** 评分，1~5 的整数，库表有 CHECK 约束兜底。 */
    @Column(name = "rating", nullable = false)
    private Integer rating;

    /** 评价内容，不超过 200 字，可为空。 */
    @Column(name = "content", length = 200)
    private String content;
}
