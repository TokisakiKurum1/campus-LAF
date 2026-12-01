package com.campusmarket.service;

import com.campusmarket.dto.ItemResponse;

/**
 * 审核业务接口。
 */
public interface ReviewService {

    /** 审核通过：待审核 → 已公开，同时写入发布时间与 30 天过期时间。 */
    ItemResponse approve(Long itemId);
}
