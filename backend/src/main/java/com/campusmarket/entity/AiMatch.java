package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * AI 撮合结果：一条信息发布后命中的"可能相关"的另一条信息。
 *
 * <p>只做展示与通知，不改变任何业务状态；同一对信息由唯一索引保证只记一次。</p>
 */
@Entity
@Table(name = "ai_match")
public class AiMatch extends BaseEntity {

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "matched_item_id", nullable = false)
    private Long matchedItemId;

    @Column(name = "score", nullable = false)
    private Integer score;

    @Column(name = "reason", length = 200)
    private String reason;

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public Long getMatchedItemId() {
        return matchedItemId;
    }

    public void setMatchedItemId(Long matchedItemId) {
        this.matchedItemId = matchedItemId;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
