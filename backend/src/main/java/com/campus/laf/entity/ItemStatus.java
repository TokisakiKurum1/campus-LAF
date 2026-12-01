package com.campus.laf.entity;

/**
 * 信息状态：待认领 / 已认领 / 已关闭
 */
public enum ItemStatus {
    PENDING("待认领"),
    CLAIMED("已认领"),
    CLOSED("已关闭");

    private final String label;

    ItemStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
