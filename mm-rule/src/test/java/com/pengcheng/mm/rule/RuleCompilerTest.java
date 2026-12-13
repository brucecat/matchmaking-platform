package com.pengcheng.mm.rule;

import com.pengcheng.mm.enums.ConstraintType;
import com.pengcheng.mm.enums.Device;
import com.pengcheng.mm.enums.Role;
import com.pengcheng.mm.model.Player;
import com.pengcheng.mm.model.Team;
import com.pengcheng.mm.rule.model.MatchConstraint;
import com.pengcheng.mm.rule.model.MatchRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 规则编译器测试
 */
class RuleCompilerTest {

    private MatchRule buildRule() {
        return MatchRule.builder()
                .ruleId("r1")
                .name("test")
                .game("arena")
                .mode("ranked")
                .version("v1")
                .targetTeamSize(10)
                .constraints(List.of(
                        MatchConstraint.builder().id("c1").type(ConstraintType.HARD)
                                .dimension("device").operator("eq").value(0).weight(1.0)
                                .relaxable(false).build(),
                        MatchConstraint.builder().id("c2").type(ConstraintType.HARD)
                                .dimension("risk").operator("eq").value(0).weight(1.0)
                                .relaxable(false).build(),
                        MatchConstraint.builder().id("s1").type(ConstraintType.SOFT)
                                .dimension("mmr").operator("lte").value(100).weight(2.0)
                                .relaxable(true).build()
                ))
                .build();
    }

    @Test
    void testDeviceHardConstraint() {
        RuleCompiler compiler = new RuleCompiler();
        RuleCompiler.CompiledRule compiled = compiler.compile(buildRule());

        Player pcPlayer = Player.builder().playerId("p1").device(Device.PC).role(Role.TANK).mmr(1000).build();
        Player consolePlayer = Player.builder().playerId("p2").device(Device.CONSOLE).role(Role.DPS).mmr(1050).build();

        Team pcTeam = Team.builder().teamId("t1").players(List.of(pcPlayer)).build();
        Team consoleTeam = Team.builder().teamId("t2").players(List.of(consolePlayer)).build();

        // 设备不同，硬约束应拒绝
        assertFalse(compiled.filter().acceptBetween(pcTeam, consoleTeam));

        // 设备相同，应接受
        Player pcPlayer2 = Player.builder().playerId("p3").device(Device.PC).role(Role.DPS).mmr(1010).build();
        Team pcTeam2 = Team.builder().teamId("t3").players(List.of(pcPlayer2)).build();
        assertTrue(compiled.filter().acceptBetween(pcTeam, pcTeam2));
    }

    @Test
    void testScoringFunctionProducesItems() {
        RuleCompiler compiler = new RuleCompiler();
        RuleCompiler.CompiledRule compiled = compiler.compile(buildRule());

        Player p1 = Player.builder().playerId("p1").device(Device.PC).role(Role.TANK).mmr(1000).rtt(30).build();
        Player p2 = Player.builder().playerId("p2").device(Device.PC).role(Role.DPS).mmr(1100).rtt(40).build();

        Team t1 = Team.builder().teamId("t1").players(List.of(p1)).build();
        Team t2 = Team.builder().teamId("t2").players(List.of(p2)).build();

        var items = compiled.scoring().score(List.of(t1, t2));
        assertFalse(items.isEmpty());
        // 应有 mmr_var、rtt、role_gap、team_compensation 四项
        assertTrue(items.stream().anyMatch(i -> i.getDimension().equals("mmr_var")));
    }
}
