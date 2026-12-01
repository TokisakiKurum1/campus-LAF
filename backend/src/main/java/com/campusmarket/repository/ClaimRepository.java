package com.campusmarket.repository;

import com.campusmarket.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 认领单仓储。
 */
public interface ClaimRepository extends JpaRepository<Claim, Long> {
}
