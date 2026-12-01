package com.campusmarket.repository;

import com.campusmarket.entity.ClaimReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 交接评价仓储。
 */
public interface ClaimReviewRepository extends JpaRepository<ClaimReview, Long> {

    /** 判断某条认领单是否已评价（业务层先查，库表唯一索引兜底）。 */
    boolean existsByClaimId(Long claimId);

    /** 某个用户收到的评价，按时间倒序（同一秒内按 id 倒序，保证结果稳定）。 */
    Page<ClaimReview> findByRevieweeIdOrderByCreatedAtDescIdDesc(Long revieweeId, Pageable pageable);
}
