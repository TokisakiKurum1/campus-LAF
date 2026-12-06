package com.campusmarket.repository;

import com.campusmarket.entity.Item;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 失物信息仓储。
 */
public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findByStatus(String status);

    /** 定时过期扫描：按状态与到期时间筛。 */
    List<Item> findByStatusInAndExpireAtBefore(Collection<String> statuses, LocalDateTime before);

    /** 我的发布：本人可见全部状态（含待审核、已驳回、已下架）。 */
    Page<Item> findByPublisherId(Long publisherId, Pageable pageable);

    /** 我的发布详情：限定发布者本人，避免越权读到别人未公开的草稿与驳回原因。 */
    Optional<Item> findByIdAndPublisherId(Long id, Long publisherId);

    /**
     * 悲观写锁：确认认领时先把信息行锁住，保证"改状态 + 取消其余申请"在同一把锁下完成，
     * 避免两个发布者/两次点击并发确认导致一条信息出现两条已接受认领单。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Item i where i.id = :id")
    Optional<Item> findByIdForUpdate(@Param("id") Long id);

    /**
     * 公开检索：只返回"已公开 / 认领中"。
     *
     * <p>筛选条件全部可选：分类、类型、地点、关键词（标题或描述）、发生时间区间；
     * 排序由 Pageable 传入（最新发布 / 最早发布）。</p>
     */
    @Query("""
            select i from Item i
            where i.status in ('PUBLISHED', 'CLAIMING')
              and (:categoryId is null or i.categoryId = :categoryId)
              and (:type is null or i.type = :type)
              and (:locationId is null or i.locationId = :locationId)
              and (:keyword is null
                   or i.title like concat('%', :keyword, '%')
                   or i.description like concat('%', :keyword, '%'))
              and (:dateFrom is null or i.eventTime >= :dateFrom)
              and (:dateTo is null or i.eventTime <= :dateTo)
            """)
    Page<Item> searchPublic(@Param("categoryId") Long categoryId,
                            @Param("type") String type,
                            @Param("locationId") Long locationId,
                            @Param("keyword") String keyword,
                            @Param("dateFrom") LocalDateTime dateFrom,
                            @Param("dateTo") LocalDateTime dateTo,
                            Pageable pageable);

    /** 待审队列：只查待审核，支持按类型与关键词筛选。 */    @Query("""
            select i from Item i
            where i.status = 'PENDING_REVIEW'
              and (:type is null or i.type = :type)
              and (:keyword is null
                   or i.title like concat('%', :keyword, '%')
                   or i.description like concat('%', :keyword, '%'))
            """)
    Page<Item> searchPending(@Param("type") String type,
                             @Param("keyword") String keyword,
                             Pageable pageable);

    /** 看板：按状态统计条数。 */
    @Query("select i.status, count(i) from Item i group by i.status")
    List<Object[]> countGroupByStatus();

    /** 看板：按分类统计"在架 + 已归还"条数。 */
    @Query("""
            select i.categoryId, count(i) from Item i
            where i.status in ('PUBLISHED', 'CLAIMING', 'RETURNED')
            group by i.categoryId
            """)
    List<Object[]> countGroupByCategory();

    /** 看板：最近 N 天每天新增条数（按创建日期分组）。 */
    @Query("""
            select function('date', i.createdAt), count(i) from Item i
            where i.createdAt >= :from
            group by function('date', i.createdAt)
            order by function('date', i.createdAt)
            """)
    List<Object[]> countDailySince(@Param("from") LocalDateTime from);

    /**
     * AI 撮合候选：相反类型（寻物 ↔ 招领）、仍公开、同分类或同地点、近 N 天。
     *
     * <p>召回刻意收窄——候选越少，模型判断越稳，token 也越省；
     * 真正的相似度由模型打分，这里只负责"把可能沾边的捞出来"。</p>
     */
    @Query("""
            select i from Item i
            where i.id <> :excludeId
              and i.type <> :type
              and i.status in ('PUBLISHED', 'CLAIMING')
              and i.createdAt >= :since
              and (i.categoryId = :categoryId or i.locationId = :locationId)
            order by i.createdAt desc
            """)
    List<Item> findMatchCandidates(@Param("excludeId") Long excludeId,
                                   @Param("type") String type,
                                   @Param("categoryId") Long categoryId,
                                   @Param("locationId") Long locationId,
                                   @Param("since") LocalDateTime since,
                                   Pageable pageable);
}
