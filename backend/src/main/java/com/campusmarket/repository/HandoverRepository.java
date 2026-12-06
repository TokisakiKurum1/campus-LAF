package com.campusmarket.repository;

import com.campusmarket.entity.Handover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 交接表单当前版本仓储。一条认领单最多一份（库里有 uk_handover_claim 唯一索引）。
 */
public interface HandoverRepository extends JpaRepository<Handover, Long> {

    Optional<Handover> findByClaimId(Long claimId);
}
