package com.pengcheng.mm.rule.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 匹配规则 —— 一个玩法的一套规则
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchRule {

    /** 规则 ID */
    private String ruleId;

    /** 规则名称 */
    private String name;

    /** 游戏 */
    private String game;

    /** 玩法模式 */
    private String mode;

    /** 版本号（灰度/回滚/追溯用） */
    private String version;

    /** 目标队伍规模（总人数） */
    private int targetTeamSize;

    /** 约束列表 */
    private List<MatchConstraint> constraints;

    /** 最大等待时长（毫秒），超过触发放宽 */
    private long maxWaitMillis;
}
