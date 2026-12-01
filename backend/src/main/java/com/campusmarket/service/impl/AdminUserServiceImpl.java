package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.UserResponse;
import com.campusmarket.entity.AppUser;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.service.AdminUserService;
import lombok.RequiredArgsConstructor;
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

    private final AppUserRepository appUserRepository;

    @Override
    @Transactional
    public UserResponse updateRole(Long userId, String role) {
        if (!ASSIGNABLE_ROLES.contains(role)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "未知角色：" + role);
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));

        user.setRole(role);
        return UserResponse.from(appUserRepository.saveAndFlush(user));
    }
}
