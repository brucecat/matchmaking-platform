package com.pengcheng.mm.enums;

/**
 * 约束类型 —— 硬约束必须满足，软约束参与评分
 */
public enum ConstraintType {
    HARD("硬约束"),
    SOFT("软约束");

    private final String label;

    ConstraintType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
