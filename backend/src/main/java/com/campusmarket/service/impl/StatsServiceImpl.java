package com.campusmarket.service.impl;

import com.campusmarket.dto.StatsResponse;
import com.campusmarket.entity.Category;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 后台看板实现：数字全部实时聚合，不落统计表。
 *
 * <p>学校体量（万级条数）下这样最省事；如果将来数据量上来，再考虑加汇总表或缓存。</p>
 */
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private static final Map<String, String> ITEM_STATUS_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> CLAIM_STATUS_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> ROLE_LABELS = new LinkedHashMap<>();
    private static final int TREND_DAYS = 7;

    static {
        ITEM_STATUS_LABELS.put("PENDING_REVIEW", "待审核");
        ITEM_STATUS_LABELS.put("PUBLISHED", "已公开");
        ITEM_STATUS_LABELS.put("CLAIMING", "认领中");
        ITEM_STATUS_LABELS.put("RETURNED", "已归还");
        ITEM_STATUS_LABELS.put("REJECTED", "已驳回");
        ITEM_STATUS_LABELS.put("CLOSED", "已关闭");
        ITEM_STATUS_LABELS.put("TAKEN_DOWN", "已下架");
        ITEM_STATUS_LABELS.put("EXPIRED", "已过期");

        CLAIM_STATUS_LABELS.put("PENDING", "待处理");
        CLAIM_STATUS_LABELS.put("ACCEPTED", "已接受");
        CLAIM_STATUS_LABELS.put("COMPLETED", "已完成");
        CLAIM_STATUS_LABELS.put("REJECTED", "已拒绝");
        CLAIM_STATUS_LABELS.put("CANCELLED", "已取消");
        CLAIM_STATUS_LABELS.put("EXPIRED", "已失效");

        ROLE_LABELS.put("STUDENT", "学生");
        ROLE_LABELS.put("ADMIN", "管理员");
        ROLE_LABELS.put("SUPER_ADMIN", "超级管理员");
    }

    private final ItemRepository itemRepository;
    private final ClaimRepository claimRepository;
    private final CategoryRepository categoryRepository;
    private final AppUserRepository appUserRepository;

    @Override
    @Transactional(readOnly = true)
    public StatsResponse overview() {
        Map<String, Long> itemCounts = toCountMap(itemRepository.countGroupByStatus());
        Map<String, Long> claimCounts = toCountMap(claimRepository.countGroupByStatus());
        Map<String, Long> roleCounts = toCountMap(appUserRepository.countGroupByRole());

        long totalItems = itemCounts.values().stream().mapToLong(Long::longValue).sum();
        long publicItems = itemCounts.getOrDefault("PUBLISHED", 0L) + itemCounts.getOrDefault("CLAIMING", 0L);
        long totalClaims = claimCounts.values().stream().mapToLong(Long::longValue).sum();
        long totalUsers = roleCounts.values().stream().mapToLong(Long::longValue).sum();

        Map<Long, String> categoryNames = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (left, right) -> left));
        List<StatsResponse.Bucket> byCategory = new ArrayList<>();
        for (Object[] row : itemRepository.countGroupByCategory()) {
            Long categoryId = ((Number) row[0]).longValue();
            long count = ((Number) row[1]).longValue();
            byCategory.add(new StatsResponse.Bucket(
                    String.valueOf(categoryId),
                    categoryNames.getOrDefault(categoryId, "未分类"),
                    count));
        }
        byCategory.sort((left, right) -> Long.compare(right.value(), left.value()));

        LocalDate today = LocalDate.now();
        LocalDateTime from = today.minusDays(TREND_DAYS - 1L).atStartOfDay();
        Map<String, Long> daily = new LinkedHashMap<>();
        for (Object[] row : itemRepository.countDailySince(from)) {
            daily.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        List<StatsResponse.DailyPoint> last7Days = new ArrayList<>(TREND_DAYS);
        for (int i = TREND_DAYS - 1; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            last7Days.add(new StatsResponse.DailyPoint(date, daily.getOrDefault(date, 0L)));
        }

        return new StatsResponse(
                totalItems,
                publicItems,
                totalClaims,
                totalUsers,
                buckets(ITEM_STATUS_LABELS, itemCounts),
                buckets(CLAIM_STATUS_LABELS, claimCounts),
                buckets(ROLE_LABELS, roleCounts),
                byCategory,
                last7Days);
    }

    private static Map<String, Long> toCountMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(
                row -> String.valueOf(row[0]),
                row -> ((Number) row[1]).longValue(),
                Long::sum,
                LinkedHashMap::new));
    }

    /** 按预定义顺序输出，没有数据的键补 0，前端图例顺序稳定。 */
    private static List<StatsResponse.Bucket> buckets(Map<String, String> labels, Map<String, Long> counts) {
        return labels.entrySet().stream()
                .map(entry -> new StatsResponse.Bucket(
                        entry.getKey(), entry.getValue(), counts.getOrDefault(entry.getKey(), 0L)))
                .toList();
    }
}
