package com.campusmarket.service.impl;

import com.campusmarket.dto.AuditLogResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.AuditLog;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.service.AuditLogService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 审计日志查询实现。
 *
 * <p>用 Specification 拼条件而不是一条超长 JPQL：任一筛选项为空就不加该条件，
 * 避免 {@code :param is null} 在部分数据库/Hibernate 版本上被推断成错误类型。</p>
 *
 * <p>{@code to} 按「当天结束」处理（{@code < to+1 天 00:00}），
 * 这样前端选同一天也能查到当天的记录。</p>
 */
@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final AuditLogRepository auditLogRepository;
    private final AppUserRepository appUserRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(int page,
                                              int pageSize,
                                              Long operatorId,
                                              String action,
                                              String targetType,
                                              Long targetId,
                                              LocalDate from,
                                              LocalDate to) {
        PageRequest pageable = PageRequest.of(
                page < 1 ? 0 : page - 1,
                pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );
        Specification<AuditLog> spec = buildSpec(operatorId, action, targetType, targetId, from, to);
        Page<AuditLog> result = auditLogRepository.findAll(spec, pageable);

        Map<Long, String> nicknames = nicknamesOf(result.getContent().stream()
                .map(AuditLog::getOperatorId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet()));

        return PageResponse.of(result, auditLog -> AuditLogResponse.from(auditLog, nicknames.get(auditLog.getOperatorId())));
    }

    private Specification<AuditLog> buildSpec(Long operatorId,
                                              String action,
                                              String targetType,
                                              Long targetId,
                                              LocalDate from,
                                              LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (operatorId != null) {
                predicates.add(cb.equal(root.get("operatorId"), operatorId));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(root.get("action"), action.trim()));
            }
            if (targetType != null && !targetType.isBlank()) {
                predicates.add(cb.equal(root.get("targetType"), targetType.trim()));
            }
            if (targetId != null) {
                predicates.add(cb.equal(root.get("targetId"), targetId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()));
            }
            if (to != null) {
                LocalDateTime exclusiveEnd = to.plusDays(1).atStartOfDay();
                predicates.add(cb.lessThan(root.get("createdAt"), exclusiveEnd));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Map<Long, String> nicknamesOf(Set<Long> operatorIds) {
        if (operatorIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> nicknames = new HashMap<>();
        for (AppUser user : appUserRepository.findAllById(operatorIds)) {
            nicknames.put(user.getId(), user.getNickname());
        }
        return nicknames;
    }
}
