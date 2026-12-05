package com.campusmarket.repository;

import com.campusmarket.entity.Claim;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 认领单仓储。
 */
public interface ClaimRepository extends JpaRepository<Claim, Long> {

    /** 某条信息下指定状态的认领单（接受时批量处理、下架时批量失效）。 */
    List<Claim> findByItemIdAndStatus(Long itemId, String status);

    /** 某条信息下多个状态的认领单（例如"待处理 + 已接受"）。 */
    List<Claim> findByItemIdAndStatusIn(Long itemId, Collection<String> statuses);

    /** 某条信息下收到的认领单分页（发布者视角）。 */
    Page<Claim> findByItemIdAndStatusIn(Long itemId, Collection<String> statuses, Pageable pageable);

    /** 我方申请：买家视角。 */
    Page<Claim> findByClaimantId(Long claimantId, Pageable pageable);

    /** 我收到的申请：卖家视角，按信息归属人反查。 */
    @Query("""
            select c from Claim c
            join Item i on c.itemId = i.id
            where i.publisherId = :publisherId
            """)
    Page<Claim> findReceivedByPublisher(@Param("publisherId") Long publisherId, Pageable pageable);

    /** 定时任务：指定状态且已过截止时间的认领单。 */
    List<Claim> findByStatusAndExpireAtBefore(String status, LocalDateTime before);

    /** 定时任务：已接受、一方确认超过 48h 仍未双确认的认领单。 */
    List<Claim> findByStatusAndPublisherConfirmedAtBefore(String status, LocalDateTime before);

    List<Claim> findByStatusAndClaimantConfirmedAtBefore(String status, LocalDateTime before);

    /** 看板：按状态统计认领单条数。 */
    @Query("select c.status, count(c) from Claim c group by c.status")
    List<Object[]> countGroupByStatus();
}
