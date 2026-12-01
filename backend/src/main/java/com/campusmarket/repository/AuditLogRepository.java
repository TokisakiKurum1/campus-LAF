package com.campusmarket.repository;

import com.campusmarket.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 审核与操作日志仓储。只增不改不删。
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
