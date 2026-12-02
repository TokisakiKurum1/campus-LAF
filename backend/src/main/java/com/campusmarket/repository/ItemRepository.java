package com.campusmarket.repository;

import com.campusmarket.entity.Item;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 失物信息仓储。
 */
public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findByStatus(String status);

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
     * 公开检索：只返回"已公开 / 认领中"，分类与关键词可选，关键词匹配标题或描述。
     * 排序由 Pageable 传入（当前只支持"最新发布"：published_at desc, id desc）。
     */
    @Query("""
            select i from Item i
            where i.status in ('PUBLISHED', 'CLAIMING')
              and (:categoryId is null or i.categoryId = :categoryId)
              and (:keyword is null
                   or i.title like concat('%', :keyword, '%')
                   or i.description like concat('%', :keyword, '%'))
            """)
    Page<Item> searchPublic(@Param("categoryId") Long categoryId,
                            @Param("keyword") String keyword,
                            Pageable pageable);

    /** 待审队列：只查待审核，支持按类型与关键词筛选。 */
    @Query("""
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
}
