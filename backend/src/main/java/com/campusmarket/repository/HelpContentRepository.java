package com.campusmarket.repository;

import com.campusmarket.entity.HelpContent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 帮助页内容仓储（取件流程、地点、开放时间、常见问题）。
 */
public interface HelpContentRepository extends JpaRepository<HelpContent, Long> {

    List<HelpContent> findByEnabledTrueOrderBySortOrderAscIdAsc();
}
