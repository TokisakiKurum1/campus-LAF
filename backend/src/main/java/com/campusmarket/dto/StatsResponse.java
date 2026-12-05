package com.campusmarket.dto;

import java.util.List;

/**
 * 后台数据看板。
 *
 * <p>所有数字都实时来自数据库（不走缓存），字段名与前端图表一一对应。</p>
 */
public record StatsResponse(
        long totalItems,
        long publicItems,
        long totalClaims,
        long totalUsers,
        List<Bucket> itemStatus,
        List<Bucket> claimStatus,
        List<Bucket> usersByRole,
        List<Bucket> byCategory,
        List<DailyPoint> last7Days
) {

    /** 通用「名称 + 数量」桶，label 是给图表显示的中文。 */
    public record Bucket(String key, String label, long value) {
    }

    /** 最近 7 天每天的发布量。 */
    public record DailyPoint(String date, long value) {
    }
}
