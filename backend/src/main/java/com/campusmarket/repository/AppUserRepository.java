package com.campusmarket.repository;

import com.campusmarket.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 用户仓储。账号即学号。
 */
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByStudentNo(String studentNo);

    boolean existsByStudentNo(String studentNo);
}
