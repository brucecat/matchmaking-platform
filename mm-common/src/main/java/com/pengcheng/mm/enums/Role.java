package com.pengcheng.mm.enums;

/**
 * 角色位置（用于队伍组合的硬约束：位置完整性）
 */
public enum Role {
    TANK("坦克"),
    DPS("输出"),
    SUPPORT("辅助"),
    FLEX("自由位");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
