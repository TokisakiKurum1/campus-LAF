package com.campusmarket.service;

import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.ReviewCreateRequest;
import com.campusmarket.dto.ReviewResponse;

/**
 * 交接评价：申请人对发布者的评分与文字评价。
 */
public interface EvaluationService {

    /**
     * 提交评价。只有该认领单的申请人、且认领单已"已完成"才能评价，一条认领单只能评价一次。
     *
     * @param claimId       认领单 id
     * @param request       评分与内容
     * @param currentUserId 当前登录人
     */
    ReviewResponse create(Long claimId, ReviewCreateRequest request, Long currentUserId);

    /**
     * 某个用户收到的评价（公开接口），按时间倒序分页。
     */
    PageResponse<ReviewResponse> listByReviewee(Long revieweeId, int page, int pageSize);
}
