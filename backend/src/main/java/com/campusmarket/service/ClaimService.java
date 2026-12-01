package com.campusmarket.service;

import com.campusmarket.dto.ClaimResponse;

/**
 * 认领单业务接口。
 */
public interface ClaimService {

    /** 查看认领单详情：只有认领人与发布者可以看，其余人一律 10007。 */
    ClaimResponse getById(Long claimId, Long currentUserId);
}
