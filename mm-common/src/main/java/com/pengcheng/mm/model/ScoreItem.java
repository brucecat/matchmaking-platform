package com.pengcheng.mm.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 评分明细项（决策回放用）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreItem {

    /** 评分维度 */
    private String dimension;

    /** 分值 */
    private double value;

    /** 权重 */
    private double weight;

    /** 说明 */
    private String note;
}
