package com.campusmarket.service;

import com.campusmarket.dto.UserResponse;

/**
 * 后台用户管理业务接口。
 */
public interface AdminUserService {

    /** 修改用户角色；只有超级管理员拥有入口（`admin:list`）。 */
    UserResponse updateRole(Long userId, String role);
}
