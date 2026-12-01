package com.campusmarket.repository;

import com.campusmarket.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 角色授权仓储。
 */
public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {

    boolean existsByRoleAndPermissionId(String role, Long permissionId);

    long countByRole(String role);

    List<RolePermission> findByRole(String role);
}
