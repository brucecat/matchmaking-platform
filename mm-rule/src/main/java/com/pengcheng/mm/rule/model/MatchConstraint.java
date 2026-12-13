package com.pengcheng.mm.rule.model;

import com.pengcheng.mm.enums.ConstraintType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 匹配约束 —— 规则的原子单元
 * <p>硬约束：必须满足，不满足则直接过滤（如设备隔离、风险隔离）</p>
 * <p>软约束：参与评分，越接近目标分值越低（如段位差、RTT）</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchConstraint {

    /** 约束 ID */
    private String id;

    /** 约束类型 */
    private ConstraintType type;

    /** 约束维度（mmr/rtt/rankBucket/role/device/risk 等） */
    private String dimension;

    /** 运算符（lte/gte/eq/neq/range 等） */
    private String operator;

    /** 目标值 */
    private double value;

    /** 权重（软约束评分用） */
    private double weight;

    /** 是否可放宽（动态约束放宽用） */
    private boolean relaxable;
}
