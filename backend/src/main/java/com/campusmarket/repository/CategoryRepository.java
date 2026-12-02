package com.campusmarket.repository;

import com.campusmarket.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 分类字典仓储。
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByCode(String code);

    /** 启用中的分类，按展示顺序返回（发布表单与筛选下拉用）。 */
    List<Category> findAllByEnabledTrueOrderBySortOrderAscIdAsc();
}
