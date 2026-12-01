package com.campusmarket.repository;

import com.campusmarket.entity.Location;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 地点字典仓储。
 */
public interface LocationRepository extends JpaRepository<Location, Long> {

    Optional<Location> findByCode(String code);
}
