package com.campusmarket.dto;

import com.campusmarket.entity.AuditLog;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 审计日志视图（SA-02）。
 *
 * <p>{@code detailJson} 原样返回 JSON 字符串，由前端决定展开方式；
 * 里面只存业务快照（如角色改前改后），不含密码与完整手机号。</p>
 */
public record AuditLogResponse(
        Long id,
        Long operatorId,
        String operatorNickname,
        String action,
        String targetType,
        Long targetId,
        String reason,
        String detailJson,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt
) {

    public static AuditLogResponse from(AuditLog auditLog, String operatorNickname) {
        return new AuditLogResponse(
                auditLog.getId(),
                auditLog.getOperatorId(),
                operatorNickname,
                auditLog.getAction(),
                auditLog.getTargetType(),
                auditLog.getTargetId(),
                auditLog.getReason(),
                auditLog.getDetailJson(),
                auditLog.getCreatedAt()
        );
    }
}
