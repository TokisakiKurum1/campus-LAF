package com.campusmarket.repository;

import com.campusmarket.entity.HandoverRevision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 交接表单历史仓储。只增不改，按 revision_no 递增。
 */
public interface HandoverRevisionRepository extends JpaRepository<HandoverRevision, Long> {

    List<HandoverRevision> findByClaimIdOrderByRevisionNoDesc(Long claimId);

    Optional<HandoverRevision> findFirstByClaimIdOrderByRevisionNoDesc(Long claimId);
}
