package com.campus.laf.entity;

/**
 * 信息类型：寻物启事 / 失物招领
 */
public enum ItemType {
    LOST("寻物启事"),
    FOUND("失物招领");

    private final String label;

    ItemType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
