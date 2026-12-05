package com.campusmarket.service;

import com.campusmarket.dto.BatchReviewResponse;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.PageResponse;

import java.util.List;

/**
 * 管理端审核接口。
 *
 * <p>每次审核动作都写 audit_log（ITEM_APPROVE / ITEM_REJECT / ITEM_TAKEDOWN）。</p>
 */
public interface ReviewService {

    /** 待审队列：只返回待审核，支持类型与关键词筛选。 */
    PageResponse<ItemResponse> pending(int page, int pageSize, String type, String keyword);

    /** 审核通过：待审核 → 已公开，写 publishedAt 与 30 天过期时间。 */
    ItemResponse approve(Long itemId, Long operatorId);

    /** 审核驳回：待审核 → 已驳回，原因必填。 */
    ItemResponse reject(Long itemId, Long operatorId, String reason);

    /** 违规下架：已公开/认领中 → 已下架，原因必填；进行中的认领单置为已失效。 */
    ItemResponse takedown(Long itemId, Long operatorId, String reason);

    /**
     * 批量审核：一次最多 50 条，逐条走与单条相同的状态机与审计。
     *
     * <p>个别条目状态不允许（已被别人审过）时跳过并计数，不整批回滚——管理员能看到哪些没成功。</p>
     */
    BatchReviewResponse batch(List<Long> itemIds, String action, String reason, Long operatorId);
}
