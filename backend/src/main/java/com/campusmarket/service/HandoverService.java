package com.campusmarket.service;

import com.campusmarket.dto.HandoverRequest;
import com.campusmarket.dto.HandoverResponse;
import com.campusmarket.dto.HandoverRevisionResponse;

import java.util.List;

/**
 * 交接表单（S-08）：站内约定时间、地点、备注，双方可写、双方可读，每次保存留历史版本。
 */
public interface HandoverService {

    /** 读取当前约定；未填写时返回 filled=false 的空视图。仅认领单双方可见。 */
    HandoverResponse get(Long claimId, Long currentUserId);

    /** 保存约定：新建或覆盖当前版本，并追加一条历史。仅「已接受」状态可写。 */
    HandoverResponse save(Long claimId, HandoverRequest request, Long currentUserId);

    /** 历史版本，按版本号倒序。仅认领单双方可见。 */
    List<HandoverRevisionResponse> history(Long claimId, Long currentUserId);
}
