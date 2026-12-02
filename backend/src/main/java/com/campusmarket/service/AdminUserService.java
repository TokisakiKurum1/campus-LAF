package com.campusmarket.service;

import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.UserResponse;

/**
 * 后台用户管理业务接口。
 */
public interface AdminUserService {

    /** 用户列表：按学号/昵称搜索，关键字为空时返回全部。 */
    PageResponse<UserResponse> list(int page, int pageSize, String keyword);

    /**
     * 修改用户角色。
     *
     * <p>入口权限是 {@code admin:create}（账号管理），只授予超级管理员；
     * 这里额外要求操作人一并传入，用于自改校验与审计日志。</p>
     */
    UserResponse updateRole(Long userId, String role, Long operatorId);
}
