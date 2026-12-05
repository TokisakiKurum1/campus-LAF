package com.campusmarket.repository;

import com.campusmarket.entity.AppUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * 用户仓储。账号即学号。
 */
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByStudentNo(String studentNo);

    boolean existsByStudentNo(String studentNo);

    /**
     * 后台用户列表：关键字为空时返回全部，否则按学号或昵称模糊匹配。
     *
     * <p>用一条 JPQL 同时支持两种条件，避免派生方法名过长、也避免 null 分支各写一个方法。
     */
    @Query("""
            select u from AppUser u
            where (:keyword is null
                   or u.studentNo like concat('%', :keyword, '%')
                   or u.nickname like concat('%', :keyword, '%'))
            """)
    Page<AppUser> search(@Param("keyword") String keyword, Pageable pageable);

    /** 看板：按角色统计账号数。 */
    @Query("select u.role, count(u) from AppUser u group by u.role")
    java.util.List<Object[]> countGroupByRole();
}
