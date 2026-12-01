package com.campusmarket.service;

import com.campusmarket.dto.ClaimCreateRequest;
import com.campusmarket.dto.ClaimResponse;
import com.campusmarket.dto.PageResponse;

/**
 * 认领单业务接口（电商模板里的"订单"，本域为"认领单"）。
 */
public interface ClaimService {

    /** 发起认领：不能认领自己的信息；信息必须处于"已公开"；同一人同一信息只能有一条进行中申请。 */
    ClaimResponse create(Long itemId, ClaimCreateRequest request, Long currentUserId);

    /**
     * 发布者确认：悲观锁锁住信息行，同一事务内完成
     * 认领单 → 已接受、信息 → 认领中、其余待处理申请 → 已取消。
     */
    ClaimResponse accept(Long claimId, Long currentUserId);

    /** 发布者拒绝：待处理 → 已拒绝，原因必填。 */
    ClaimResponse reject(Long claimId, String reason, Long currentUserId);

    /** 申请人撤回：待处理 → 已取消。 */
    ClaimResponse withdraw(Long claimId, Long currentUserId);

    /** 取消交接：已接受 → 已取消，信息回到已公开。 */
    ClaimResponse cancel(Long claimId, String reason, Long currentUserId);

    /** 确认交接：双方各确认一次，两次齐了才 → 已完成，信息 → 已归还。 */
    ClaimResponse confirm(Long claimId, Long currentUserId);

    /** 认领单详情：只有认领人、发布者、管理员能看。 */
    ClaimResponse detail(Long claimId, Long currentUserId, String role);

    /** 某条信息收到的申请：仅发布者。 */
    PageResponse<ClaimResponse> received(Long itemId, int page, int pageSize, Long currentUserId);

    /** 我的认领单：role=buyer 我申请的；role=seller 我收到的。 */
    PageResponse<ClaimResponse> mine(String role, int page, int pageSize, Long currentUserId);

    /** 定时任务：超过 48h 未处理的待处理申请 → 已失效，返回处理条数。 */
    int expireOverdue();

    /** 定时任务：一方确认后 48h 未响应 → 自动完成，返回处理条数。 */
    int autoCompleteOverdue();
}
