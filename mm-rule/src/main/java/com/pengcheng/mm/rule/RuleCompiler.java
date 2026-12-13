package com.pengcheng.mm.rule;

import com.pengcheng.mm.enums.ConstraintType;
import com.pengcheng.mm.model.Player;
import com.pengcheng.mm.model.ScoreItem;
import com.pengcheng.mm.model.Team;
import com.pengcheng.mm.rule.model.MatchConstraint;
import com.pengcheng.mm.rule.model.MatchRule;

import java.util.ArrayList;
import java.util.List;

/**
 * 规则编译器 —— 将 MatchRule 编译为可执行的过滤器 + 评分函数
 * <p>硬约束 → {@link CandidateFilter}；软约束 → {@link ScoringFunction}</p>
 */
public class RuleCompiler {

    /**
     * 编译规则为过滤器和评分函数
     */
    public CompiledRule compile(MatchRule rule) {
        List<MatchConstraint> hardConstraints = rule.getConstraints().stream()
                .filter(c -> c.getType() == ConstraintType.HARD)
                .toList();
        List<MatchConstraint> softConstraints = rule.getConstraints().stream()
                .filter(c -> c.getType() == ConstraintType.SOFT)
                .toList();

        CandidateFilter filter = new CompiledCandidateFilter(hardConstraints);
        ScoringFunction scoring = new CompiledScoringFunction(softConstraints);
        return new CompiledRule(rule, filter, scoring);
    }

    public record CompiledRule(MatchRule rule, CandidateFilter filter, ScoringFunction scoring) {
    }

    /**
     * 基于硬约束的过滤器
     */
    static class CompiledCandidateFilter implements CandidateFilter {

        private final List<MatchConstraint> hardConstraints;

        CompiledCandidateFilter(List<MatchConstraint> hardConstraints) {
            this.hardConstraints = hardConstraints;
        }

        @Override
        public boolean accept(Team team) {
            // 单队伍内部：风险隔离、设备一致等
            for (MatchConstraint c : hardConstraints) {
                for (Player p : playersOf(team)) {
                    if (!check(c, p, p)) {
                        return false;
                    }
                }
            }
            return true;
        }

        @Override
        public boolean acceptBetween(Team a, Team b) {
            // 两队之间：设备一致、风险隔离、段位硬上限等
            for (MatchConstraint c : hardConstraints) {
                for (Player pa : playersOf(a)) {
                    for (Player pb : playersOf(b)) {
                        if (!check(c, pa, pb)) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        private boolean check(MatchConstraint c, Player a, Player b) {
            return switch (c.getDimension()) {
                case "device" -> a.getDevice() == b.getDevice();
                case "risk" -> a.getRiskLevel() == b.getRiskLevel();
                case "mmr" -> c.getOperator().equals("lte")
                        ? Math.abs(a.getMmr() - b.getMmr()) <= c.getValue()
                        : true;
                case "region" -> c.getOperator().equals("eq")
                        ? a.getRegion().equals(b.getRegion())
                        : true;
                default -> true;
            };
        }
    }

    /**
     * 基于软约束的评分函数
     * <p>费用综合：MMR 差、组队强度补偿、角色缺口、RTT、等待时长</p>
     */
    static class CompiledScoringFunction implements ScoringFunction {

        private final List<MatchConstraint> softConstraints;

        CompiledScoringFunction(List<MatchConstraint> softConstraints) {
            this.softConstraints = softConstraints;
        }

        @Override
        public List<ScoreItem> score(List<Team> teams) {
            List<ScoreItem> items = new ArrayList<>();
            List<Player> all = teams.stream().flatMap(t -> t.getPlayers().stream()).toList();

            // MMR 差（方差）
            double avgMmr = all.stream().mapToInt(Player::getMmr).average().orElse(0);
            double mmrVar = all.stream().mapToDouble(p -> Math.pow(p.getMmr() - avgMmr, 2)).average().orElse(0);
            items.add(ScoreItem.builder().dimension("mmr_var").value(mmrVar)
                    .weight(weightOf("mmr")).note("MMR 方差").build());

            // RTT 均值
            double avgRtt = all.stream().mapToInt(Player::getRtt).average().orElse(0);
            items.add(ScoreItem.builder().dimension("rtt").value(avgRtt)
                    .weight(weightOf("rtt")).note("平均 RTT").build());

            // 角色缺口（目标：尽量覆盖多个位置）
            long distinctRoles = all.stream().map(Player::getRole).distinct().count();
            double roleGap = Math.max(0, 3 - distinctRoles);
            items.add(ScoreItem.builder().dimension("role_gap").value(roleGap)
                    .weight(weightOf("role")).note("角色缺口").build());

            // 组队强度补偿（固定队 vs 散人的平衡）
            double teamCompensation = teamCompensation(teams);
            items.add(ScoreItem.builder().dimension("team_compensation").value(teamCompensation)
                    .weight(weightOf("team")).note("组队强度补偿").build());

            return items;
        }

        @Override
        public double costBetween(Player a, Player b) {
            double cost = 0;
            for (MatchConstraint c : softConstraints) {
                cost += switch (c.getDimension()) {
                    case "mmr" -> c.getWeight() * Math.abs(a.getMmr() - b.getMmr()) / 100.0;
                    case "rtt" -> c.getWeight() * Math.max(a.getRtt(), b.getRtt()) / 100.0;
                    default -> 0;
                };
            }
            return cost;
        }

        private double weightOf(String dimension) {
            return softConstraints.stream()
                    .filter(c -> c.getDimension().equals(dimension))
                    .mapToDouble(MatchConstraint::getWeight)
                    .findFirst().orElse(1.0);
        }

        private double teamCompensation(List<Team> teams) {
            // 固定队数量越多，组队补偿越需考虑（简化：队伍数越少越均衡）
            long fixedTeams = teams.stream().filter(Team::isFixedTeam).count();
            return fixedTeams * 0.5;
        }
    }
}
