package com.pengcheng.mm.match;

import com.pengcheng.mm.enums.ConstraintType;
import com.pengcheng.mm.rule.model.MatchConstraint;
import com.pengcheng.mm.rule.model.MatchRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 动态约束放宽测试
 */
class ConstraintRelaxerTest {

    @Test
    void testRelaxationIncreasesOverTime() {
        ConstraintRelaxer relaxer = new ConstraintRelaxer();

        MatchRule rule = MatchRule.builder()
                .ruleId("r1").name("t").game("g").mode("m").version("v1").targetTeamSize(10)
                .constraints(List.of(
                        MatchConstraint.builder().id("c1").type(ConstraintType.HARD)
                                .dimension("mmr").operator("lte").value(300).weight(1.0)
                                .relaxable(true).build(),
                        MatchConstraint.builder().id("c2").type(ConstraintType.HARD)
                                .dimension("device").operator("eq").value(0).weight(1.0)
                                .relaxable(false).build()
                ))
                .build();

        // 等待 0ms
        var relaxed0 = relaxer.relax(rule, 0);
        double mmrValue0 = relaxed0.stream().filter(c -> c.getDimension().equals("mmr")).findFirst().get().getValue();
        assertEquals(300.0, mmrValue0, 0.001);

        // 等待 30s（应放宽）
        var relaxed30 = relaxer.relax(rule, 30000);
        double mmrValue30 = relaxed30.stream().filter(c -> c.getDimension().equals("mmr")).findFirst().get().getValue();
        assertTrue(mmrValue30 > mmrValue0, "等待时间越长，MMR 范围应越宽");

        // 不可放宽约束保持不变
        double deviceValue0 = relaxed0.stream().filter(c -> c.getDimension().equals("device")).findFirst().get().getValue();
        double deviceValue30 = relaxed30.stream().filter(c -> c.getDimension().equals("device")).findFirst().get().getValue();
        assertEquals(deviceValue0, deviceValue30);
    }
}
