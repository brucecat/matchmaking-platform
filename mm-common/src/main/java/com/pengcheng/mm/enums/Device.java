package com.pengcheng.mm.enums;

/**
 * 输入设备类型 —— 不可放宽的硬约束（键鼠/手柄隔离）
 */
public enum Device {
    PC("键鼠"),
    CONSOLE("手柄"),
    MOBILE("触屏");

    private final String label;

    Device(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
