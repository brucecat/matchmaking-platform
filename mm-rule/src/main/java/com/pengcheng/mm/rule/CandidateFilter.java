package com.pengcheng.mm.rule;

import com.pengcheng.mm.model.Player;
import com.pengcheng.mm.model.Team;

import java.util.List;

/**
 * 候选过滤器 —— 硬约束检查（规则编译产物）
 */
public interface CandidateFilter {

    /**
     * 判断一个玩家/队伍是否满足硬约束
     *
     * @param team 待检查的队伍（单人队即单个玩家）
     * @return true 表示通过硬约束
     */
    boolean accept(Team team);

    /**
     * 判断两个队伍之间是否满足硬约束（互相可匹配）
     */
    boolean acceptBetween(Team a, Team b);

    /**
     * 获取所有玩家（供过滤使用）
     */
    default List<Player> playersOf(Team team) {
        return team.getPlayers();
    }
}
