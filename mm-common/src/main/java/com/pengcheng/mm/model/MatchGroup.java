package com.pengcheng.mm.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 匹配结果队伍（最小费用流输出）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchGroup {

    /** 队伍组合 ID */
    private String groupId;

    /** 组合内的队伍 */
    private List<Team> teams;

    /** 所有玩家 */
    private List<Player> players;

    /** 综合评分 */
    private double score;

    /** 评分明细 */
    private List<ScoreItem> scoreDetail;
}
