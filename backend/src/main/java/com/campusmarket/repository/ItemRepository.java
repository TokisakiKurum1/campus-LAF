package com.campusmarket.repository;

import com.campusmarket.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 失物信息仓储。
 */
public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findByStatus(String status);
}
