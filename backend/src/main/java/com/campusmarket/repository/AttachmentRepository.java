package com.campusmarket.repository;

import com.campusmarket.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * 附件仓储。当前只用于失物信息图片（ownerType = ITEM），
 * 用 owner_type + owner_id 的多态方式关联，不额外建图片表。
 */
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    /** 单条信息的所有图片，按展示顺序。 */
    List<Attachment> findByOwnerTypeAndOwnerIdOrderBySortOrderAscIdAsc(String ownerType, Long ownerId);

    /** 列表页批量取图，避免 N+1 查询。 */
    List<Attachment> findByOwnerTypeAndOwnerIdInOrderBySortOrderAscIdAsc(String ownerType, Collection<Long> ownerIds);

    /** 覆盖式更新前的清理。 */
    void deleteByOwnerTypeAndOwnerId(String ownerType, Long ownerId);
}
