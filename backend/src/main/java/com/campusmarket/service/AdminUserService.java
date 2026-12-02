package com.campusmarket.service;

import com.campusmarket.dto.UserResponse;

/**
 * 后台用户管理业务接口。
 */
public interface AdminUserService {

    /**
     * 修改用户角色。
     *
     * <p>入口权限是 {@code admin:create}（账号管理），只授予超级管理员；
     * 这里额外要求操作人一并传入，用于自改校验与审计日志。</p>
     */
    UserResponse updateRole(Long userId, String role, Long operatorId);
}
