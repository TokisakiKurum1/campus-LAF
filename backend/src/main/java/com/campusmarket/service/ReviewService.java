package com.campusmarket.service;

import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.PageResponse;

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
}
