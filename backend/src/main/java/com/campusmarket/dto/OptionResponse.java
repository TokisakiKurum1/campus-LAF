package com.campusmarket.dto;

/**
 * 下拉选项（分类、地点等字典项）。
 *
 * <p>{@code group} 用于地点按校区/片区分组；分类没有分组时返回 {@code null}。
 */
public record OptionResponse(
        Long id,
        String code,
        String name,
        String group
) {
}
