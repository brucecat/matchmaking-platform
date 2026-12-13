package com.pengcheng.mm.bootstrap.config;

import com.pengcheng.mm.bootstrap.service.MatchmakingService;
import com.pengcheng.mm.enums.Device;
import com.pengcheng.mm.enums.Role;
import com.pengcheng.mm.model.MatchRequest;
import com.pengcheng.mm.model.Player;
import com.pengcheng.mm.model.Team;
import com.pengcheng.mm.rule.model.MatchConstraint;
import com.pengcheng.mm.rule.model.MatchRule;
import com.pengcheng.mm.enums.ConstraintType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * 演示数据初始化器 —— 启动时注册默认规则 + 生成演示玩家
 */
@Component
public class DemoDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final MatchmakingService service;
    private final Random random = new Random(42);

    public DemoDataInitializer(MatchmakingService service) {
        this.service = service;
    }

    @Override
    public void run(String... args) {
        registerDefaultRules();
        generateDemoPlayers();
        log.info("[Demo] 演示数据初始化完成");
    }

    private void registerDefaultRules() {
        MatchRule rule = MatchRule.builder()
                .ruleId("rule-rank-5v5")
                .name("5v5 排位匹配规则")
                .game("arena")
                .mode("ranked")
                .version("v1.0.0")
                .targetTeamSize(4)
                .maxWaitMillis(30000)
                .constraints(List.of(
                        // 硬约束
                        MatchConstraint.builder().id("c1").type(ConstraintType.HARD)
                                .dimension("device").operator("eq").value(0).weight(1.0)
                                .relaxable(false).build(),
                        MatchConstraint.builder().id("c2").type(ConstraintType.HARD)
                                .dimension("risk").operator("eq").value(0).weight(1.0)
                                .relaxable(false).build(),
                        MatchConstraint.builder().id("c3").type(ConstraintType.HARD)
                                .dimension("mmr").operator("lte").value(300).weight(1.0)
                                .relaxable(true).build(),
                        // 软约束
                        MatchConstraint.builder().id("s1").type(ConstraintType.SOFT)
                                .dimension("mmr").operator("lte").value(100).weight(2.0)
                                .relaxable(true).build(),
                        MatchConstraint.builder().id("s2").type(ConstraintType.SOFT)
                                .dimension("rtt").operator("lte").value(50).weight(1.0)
                                .relaxable(true).build(),
                        MatchConstraint.builder().id("s3").type(ConstraintType.SOFT)
                                .dimension("role").operator("eq").value(0).weight(1.5)
                                .relaxable(false).build(),
                        MatchConstraint.builder().id("s4").type(ConstraintType.SOFT)
                                .dimension("team").operator("eq").value(0).weight(1.0)
                                .relaxable(false).build()
                ))
                .build();
        service.registerRule(rule);
    }

    private void generateDemoPlayers() {
        // 集中分布：便于快速组队演示
        String[] regions = {"cn-east", "cn-east", "cn-east", "cn-south"};
        Device[] devices = {Device.PC, Device.PC, Device.PC, Device.PC, Device.PC, Device.CONSOLE};
        Role[] roles = {Role.TANK, Role.DPS, Role.SUPPORT, Role.FLEX};
        int[] rankBuckets = {12, 13, 14}; // 集中在少数段位桶

        for (int i = 0; i < 24; i++) {
            int bucket = rankBuckets[random.nextInt(rankBuckets.length)];
            Player player = Player.builder()
                    .playerId("player-" + (1000 + i))
                    .mmr(bucket * 100 + random.nextInt(50))
                    .region(regions[random.nextInt(regions.length)])
                    .rankBucket(bucket)
                    .device(devices[random.nextInt(devices.length)])
                    .role(roles[random.nextInt(roles.length)])
                    .creditLevel(80 + random.nextInt(20))
                    .rtt(20 + random.nextInt(40))
                    .build();

            Team team = Team.builder()
                    .teamId("team-" + (1000 + i))
                    .players(List.of(player))
                    .teamSize(1)
                    .mode("ranked")
                    .build();

            MatchRequest request = MatchRequest.builder()
                    .requestId(UUID.randomUUID().toString())
                    .game("arena")
                    .mode("ranked")
                    .region(player.getRegion())
                    .team(team)
                    .ruleVersion("v1.0.0")
                    .build();

            service.enqueue(request);
        }
    }
}
