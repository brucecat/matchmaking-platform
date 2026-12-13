package com.pengcheng.mm.match;

import com.pengcheng.mm.rule.model.MatchConstraint;
import com.pengcheng.mm.rule.model.MatchRule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 动态约束放宽器 —— 根据等待时长生成分阶段放宽曲线
 * <p>放宽顺序：段位范围 → 区域限制 → 跨区匹配；设备/风控等不可放宽约束始终保留</p>
 */
public class ConstraintRelaxer {

    /**
     * 根据等待时长放宽规则约束
     *
     * @param rule       原始规则
     * @param waitMillis 已等待时长
     * @return 放宽后的约束列表
     */
    public List<MatchConstraint> relax(MatchRule rule, long waitMillis) {
        List<MatchConstraint> relaxed = new ArrayList<>();
        for (MatchConstraint c : rule.getConstraints()) {
            if (!c.isRelaxable()) {
                relaxed.add(c); // 不可放宽，原样保留
                continue;
            }
            relaxed.add(relaxConstraint(c, waitMillis));
        }
        return relaxed;
    }

    /**
     * 生成放宽后的单个约束
     */
    private MatchConstraint relaxConstraint(MatchConstraint c, long waitMillis) {
        MatchConstraint copy = MatchConstraint.builder()
                .id(c.getId())
                .type(c.getType())
                .dimension(c.getDimension())
                .operator(c.getOperator())
                .value(c.getValue())
                .weight(c.getWeight())
                .relaxable(c.isRelaxable())
                .build();

        // 放宽阶段：0-10s 段位，10-20s 区域，20s+ 跨区
        double relaxationFactor = relaxationFactor(waitMillis);
        switch (c.getDimension()) {
            case "mmr" -> copy.setValue(c.getValue() * (1 + relaxationFactor));
            case "region" -> {
                if (relaxationFactor > 0.5) {
                    copy.setOperator("neq"); // 跨区：允许不同区域
                }
            }
            default -> {
                // 其他维度暂不放宽
            }
        }
        return copy;
    }

    /**
     * 计算放宽系数（0~1），随等待时间递增
     */
    private double relaxationFactor(long waitMillis) {
        long seconds = waitMillis / 1000;
        if (seconds < 10) {
            return seconds / 10.0 * 0.3; // 0~0.3
        } else if (seconds < 20) {
            return 0.3 + (seconds - 10) / 10.0 * 0.3; // 0.3~0.6
        } else {
            return Math.min(1.0, 0.6 + (seconds - 20) / 30.0 * 0.4); // 0.6~1.0
        }
    }

    /**
     * 返回按放宽优先级排序的约束（供展示）
     */
    public List<String> relaxationOrder() {
        return List.of("段位范围", "区域限制", "跨区匹配");
    }
}
