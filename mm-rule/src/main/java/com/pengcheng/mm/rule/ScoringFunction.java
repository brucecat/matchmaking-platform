package com.pengcheng.mm.rule;

import com.pengcheng.mm.model.Player;
import com.pengcheng.mm.model.ScoreItem;
import com.pengcheng.mm.model.Team;

import java.util.List;

/**
 * 评分函数 —— 软约束评分（规则编译产物）
 * <p>分值越低越好，最终组合选择总分最低的方案</p>
 */
public interface ScoringFunction {

    /**
     * 对一组队伍（构成一个完整对局）评分
     *
     * @param teams 对局中的队伍
     * @return 评分明细
     */
    List<ScoreItem> score(List<Team> teams);

    /**
     * 计算两个玩家之间的费用（最小费用流用）
     */
    double costBetween(Player a, Player b);
}
