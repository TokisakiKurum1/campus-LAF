package com.campusmarket.service;

import com.campusmarket.dto.AuditLogResponse;
import com.campusmarket.dto.PageResponse;

import java.time.LocalDate;

/**
 * 审计日志查询（SA-02）：按操作人、动作、对象与时间范围检索，只读。
 */
public interface AuditLogService {

    PageResponse<AuditLogResponse> list(int page,
                                       int pageSize,
                                       Long operatorId,
                                       String action,
                                       String targetType,
                                       Long targetId,
                                       LocalDate from,
                                       LocalDate to);
}
