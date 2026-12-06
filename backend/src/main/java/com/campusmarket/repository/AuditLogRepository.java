package com.campusmarket.repository;

import com.campusmarket.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * 审核与操作日志仓储。只增不改不删。
 *
 * <p>查询走 {@link JpaSpecificationExecutor}：筛选项都是可选的，
 * 用 Specification 按需拼条件比写一条超长 JPQL 更清晰。</p>
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {
}
