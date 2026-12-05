package com.campusmarket.service;

import com.campusmarket.dto.StatsResponse;

/**
 * 后台数据看板。
 */
public interface StatsService {

    /** 汇总统计：信息、认领、用户、分类与最近 7 天趋势。 */
    StatsResponse overview();
}
