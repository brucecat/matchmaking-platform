package com.pengcheng.mm.enums;

/**
 * 匹配请求状态机
 */
public enum MatchStatus {
    ENQUEUED("已入池"),
    CANDIDATE("候选召回中"),
    MATCHED("已匹配"),
    RESERVED("已预占"),
    CONFIRMED("已确认"),
    CANCELLED("已取消"),
    TIMEOUT("已超时");

    private final String label;

    MatchStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
