package com.campus.laf.entity;

/**
 * 物品分类
 */
public enum ItemCategory {
    CARD("证件卡片"),
    ELECTRONICS("电子设备"),
    BOOK("书籍资料"),
    KEY("钥匙"),
    CLOTHING("衣物"),
    DAILY("生活用品"),
    OTHER("其他");

    private final String label;

    ItemCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
