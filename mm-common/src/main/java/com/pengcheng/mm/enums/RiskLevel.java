package com.pengcheng.mm.enums;

/**
 * 风险等级 —— 作为不可跨越的隔离约束
 */
public enum RiskLevel {
    NORMAL("正常"),
    WATCH("观察"),
    HIGH("高风险"),
    BLACK("黑名单");

    private final String label;

    RiskLevel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
