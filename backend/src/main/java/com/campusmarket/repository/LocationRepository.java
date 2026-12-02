package com.campusmarket.repository;

import com.campusmarket.entity.Location;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 地点字典仓储。
 */
public interface LocationRepository extends JpaRepository<Location, Long> {

    Optional<Location> findByCode(String code);

    /** 启用中的地点，按展示顺序返回（发布表单与筛选下拉用）。 */
    List<Location> findAllByEnabledTrueOrderBySortOrderAscIdAsc();
}
