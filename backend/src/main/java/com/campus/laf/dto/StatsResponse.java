package com.campus.laf.dto;

import java.util.List;

/**
 * 首页数据看板统计结果
 */
public record StatsResponse(
        long total,
        long pending,
        long claimed,
        long closed,
        long lostCount,
        long foundCount,
        long last7Days,
        List<CategoryStat> categories
) {

    public record CategoryStat(String category, String label, long count) {
    }
}
