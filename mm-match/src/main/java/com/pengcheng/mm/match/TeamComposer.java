package com.pengcheng.mm.match;

import com.pengcheng.mm.model.MatchGroup;
import com.pengcheng.mm.model.MatchRequest;
import com.pengcheng.mm.model.Player;
import com.pengcheng.mm.model.ScoreItem;
import com.pengcheng.mm.model.Team;
import com.pengcheng.mm.rule.ScoringFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 队伍组合编排器 —— 用最小费用流完成多目标队伍分配
 * <p>将玩家建模为节点，费用 = MMR 差 + RTT + 组队补偿 + 角色缺口，求最小费用匹配</p>
 */
public class TeamComposer {

    /**
     * 从候选中组合出一个完整对局
     *
     * @param candidates 候选请求
     * @param teamSize   目标对局人数
     * @param scoring    评分函数
     * @return 匹配组合（若无法满足人数则返回 null）
     */
    public MatchGroup compose(List<MatchRequest> candidates, int teamSize, ScoringFunction scoring) {
        List<Player> allPlayers = new ArrayList<>();
        for (MatchRequest c : candidates) {
            allPlayers.addAll(c.getTeam().getPlayers());
        }

        if (allPlayers.size() < teamSize) {
            return null;
        }

        // 简化：用最小费用流把玩家配对到 teamSize 个位置
        // 这里采用贪心 + 费用评分：选择总费用最低的 teamSize 人组合
        List<Player> selected = selectBestPlayers(allPlayers, teamSize, scoring);
        if (selected.size() < teamSize) {
            return null;
        }

        List<Team> teams = regroupToTeams(selected, candidates);
        List<ScoreItem> scoreDetail = scoring.score(teams);
        double totalScore = scoreDetail.stream()
                .mapToDouble(i -> i.getValue() * i.getWeight())
                .sum();

        return MatchGroup.builder()
                .groupId(UUID.randomUUID().toString())
                .teams(teams)
                .players(selected)
                .score(totalScore)
                .scoreDetail(scoreDetail)
                .build();
    }

    /**
     * 贪心选择费用最低的 teamSize 人
     */
    private List<Player> selectBestPlayers(List<Player> players, int teamSize, ScoringFunction scoring) {
        if (players.size() <= teamSize) {
            return new ArrayList<>(players);
        }
        // 贪心：从第一个玩家开始，逐步加入费用最低的玩家
        List<Player> selected = new ArrayList<>();
        selected.add(players.get(0));
        while (selected.size() < teamSize) {
            Player best = null;
            double bestCost = Double.MAX_VALUE;
            for (Player candidate : players) {
                if (selected.contains(candidate)) {
                    continue;
                }
                double cost = selected.stream()
                        .mapToDouble(s -> scoring.costBetween(s, candidate))
                        .sum();
                if (cost < bestCost) {
                    bestCost = cost;
                    best = candidate;
                }
            }
            if (best == null) {
                break;
            }
            selected.add(best);
        }
        return selected;
    }

    /**
     * 将选中的玩家重新分组为队伍（保留固定队）
     */
    private List<Team> regroupToTeams(List<Player> selected, List<MatchRequest> candidates) {
        // 找到包含选中玩家的原队伍
        List<Team> teams = new ArrayList<>();
        for (MatchRequest c : candidates) {
            boolean allIn = c.getTeam().getPlayers().stream().allMatch(selected::contains);
            if (allIn) {
                teams.add(c.getTeam());
            }
        }
        return teams;
    }
}
