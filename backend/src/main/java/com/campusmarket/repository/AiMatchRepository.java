package com.campusmarket.repository;

import com.campusmarket.entity.AiMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * AI 撮合结果仓储。
 */
public interface AiMatchRepository extends JpaRepository<AiMatch, Long> {

    boolean existsByItemIdAndMatchedItemId(Long itemId, Long matchedItemId);

    /** 某条信息作为"新发布方"命中的结果。 */
    List<AiMatch> findByItemIdOrderByScoreDescIdAsc(Long itemId);

    /** 某条信息作为"被匹配方"命中的结果（反向查看）。 */
    List<AiMatch> findByMatchedItemIdOrderByScoreDescIdAsc(Long matchedItemId);
}
