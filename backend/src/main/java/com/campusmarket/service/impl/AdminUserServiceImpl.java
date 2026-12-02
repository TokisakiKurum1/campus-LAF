package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.AuditLog;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.AuditLogRepository;
import com.campusmarket.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 后台用户管理实现。
 */
@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    /** 只允许三个真实角色；GUEST 是授权矩阵里的伪角色，不能落到账号上。 */
    private static final Set<String> ASSIGNABLE_ROLES = Set.of("STUDENT", "ADMIN", "SUPER_ADMIN");

    private static final int MAX_PAGE_SIZE = 50;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final AppUserRepository appUserRepository;
    private final AuditLogRepository auditLogRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(int page, int pageSize, String keyword) {
        PageRequest pageable = PageRequest.of(
                page < 1 ? 0 : page - 1,
                pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );
        String normalized = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return PageResponse.of(appUserRepository.search(normalized, pageable), UserResponse::from);
    }

    @Override
    @Transactional
    public UserResponse updateRole(Long userId, String role, Long operatorId) {
        if (!ASSIGNABLE_ROLES.contains(role)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "未知角色：" + role);
        }
        if (userId.equals(operatorId)) {
            // 自己改自己：既可自降权限把唯一超管锁死，也可视为越权自升，直接禁止
            throw new BizException(ErrorCode.VALIDATION_FAILED, "不能修改自己的角色，请让其他超级管理员操作");
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));

        String before = user.getRole();
        user.setRole(role);
        AppUser saved = appUserRepository.saveAndFlush(user);
        writeAudit(operatorId, userId, before, role);
        return UserResponse.from(saved);
    }

    /**
     * 角色变更必须留痕：这是最容易出现"悄悄提权"的操作，
     * 没有审计就无法在事后回答"谁在什么时候把自己/别人升成了管理员"。
     */
    private void writeAudit(Long operatorId, Long targetUserId, String before, String after) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operatorId);
        log.setAction("ADMIN_ROLE_UPDATE");
        log.setTargetType("USER");
        log.setTargetId(targetUserId);
        log.setDetailJson("{\"from\":\"" + before + "\",\"to\":\"" + after + "\"}");
        auditLogRepository.save(log);
    }
}
