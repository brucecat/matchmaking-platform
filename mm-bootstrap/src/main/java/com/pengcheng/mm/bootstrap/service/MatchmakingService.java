package com.pengcheng.mm.bootstrap.service;

import com.pengcheng.mm.enums.Device;
import com.pengcheng.mm.enums.MatchStatus;
import com.pengcheng.mm.enums.Role;
import com.pengcheng.mm.match.ConstraintRelaxer;
import com.pengcheng.mm.match.TeamComposer;
import com.pengcheng.mm.match.TeamReservationManager;
import com.pengcheng.mm.model.*;
import com.pengcheng.mm.pool.CandidateRecaller;
import com.pengcheng.mm.pool.ConsistentHashSharder;
import com.pengcheng.mm.pool.InMemoryMatchPool;
import com.pengcheng.mm.pool.MatchPool;
import com.pengcheng.mm.replay.MatchReplayRecorder;
import com.pengcheng.mm.risk.RiskIsolationService;
import com.pengcheng.mm.rule.InMemoryRuleRepository;
import com.pengcheng.mm.rule.RuleCompiler;
import com.pengcheng.mm.rule.RuleRepository;
import com.pengcheng.mm.rule.model.MatchConstraint;
import com.pengcheng.mm.rule.model.MatchRule;
import com.pengcheng.mm.server.BattleServerScheduler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 匹配与对局编排核心服务 —— 串起整个链路
 */
public class MatchmakingService {

    private static final Logger log = LoggerFactory.getLogger(MatchmakingService.class);

    private final MatchPool matchPool = new InMemoryMatchPool();
    private final RuleRepository ruleRepository = new InMemoryRuleRepository();
    private final RuleCompiler ruleCompiler = new RuleCompiler();
    private final CandidateRecaller recaller = new CandidateRecaller();
    private final TeamComposer composer = new TeamComposer();
    private final ConstraintRelaxer relaxer = new ConstraintRelaxer();
    private final TeamReservationManager reservationManager = new TeamReservationManager(Duration.ofSeconds(30));
    private final BattleServerScheduler serverScheduler = new BattleServerScheduler();
    private final MatchReplayRecorder replayRecorder = new MatchReplayRecorder();
    private final RiskIsolationService riskService = new RiskIsolationService();

    private final Map<String, MatchTicket> tickets = new ConcurrentHashMap<>();
    private final List<BattleServer> servers = new ArrayList<>();

    public MatchmakingService() {
        initServers();
    }

    private void initServers() {
        servers.add(BattleServer.builder().serverId("srv-1").region("cn-east").load(0).capacity(10)
                .spec("standard").preWarmed(true).build());
        servers.add(BattleServer.builder().serverId("srv-2").region("cn-east").load(0).capacity(10)
                .spec("standard").preWarmed(true).build());
        servers.add(BattleServer.builder().serverId("srv-3").region("cn-south").load(0).capacity(8)
                .spec("standard").preWarmed(false).build());
        servers.add(BattleServer.builder().serverId("srv-4").region("cn-north").load(0).capacity(8)
                .spec("large").preWarmed(false).build());
    }

    /**
     * 注册规则
     */
    public void registerRule(MatchRule rule) {
        ruleRepository.save(rule);
        log.info("[Matchmaking] 规则已注册: game={}, mode={}, version={}",
                rule.getGame(), rule.getMode(), rule.getVersion());
    }

    /**
     * 玩家入池
     */
    public MatchRequest enqueue(MatchRequest request) {
        // 风险标签应用
        request.getTeam().getPlayers().forEach(riskService::applyRiskTag);
        request.setStatus(MatchStatus.ENQUEUED);
        request.setEnqueueTime(Instant.now());
        matchPool.enqueue(request);
        log.info("[Matchmaking] 玩家入池: request={}, shard={}",
                request.getRequestId(), matchPool.shardKeyOf(request));
        return request;
    }

    /**
     * 取消匹配
     */
    public void cancel(String requestId) {
        matchPool.dequeue(requestId);
        log.info("[Matchmaking] 取消匹配: request={}", requestId);
    }

    /**
     * 执行一轮匹配调度（模拟 tick）
     *
     * @return 本轮产生的对局票
     */
    public List<MatchTicket> tick() {
        List<MatchTicket> result = new ArrayList<>();
        Map<String, Integer> shardSizes = matchPool.shardSize();

        for (String shardKey : shardSizes.keySet()) {
            List<MatchRequest> candidates = matchPool.candidates(shardKey);
            if (candidates.size() < 2) {
                continue;
            }

            // 获取规则
            MatchRequest first = candidates.get(0);
            Optional<MatchRule> ruleOpt = ruleRepository.findLatest(first.getGame(), first.getMode());
            if (ruleOpt.isEmpty()) {
                continue;
            }
            MatchRule rule = ruleOpt.get();

            // 动态约束放宽：取该分片最长等待玩家的等待时长，生成放宽后的规则
            long maxWait = candidates.stream()
                    .mapToLong(this::waitMillisOf)
                    .max().orElse(0);
            List<MatchConstraint> relaxedConstraints =
                    relaxer.relax(rule, maxWait);
            MatchRule relaxedRule = MatchRule.builder()
                    .ruleId(rule.getRuleId())
                    .name(rule.getName())
                    .game(rule.getGame())
                    .mode(rule.getMode())
                    .version(rule.getVersion())
                    .targetTeamSize(rule.getTargetTeamSize())
                    .maxWaitMillis(rule.getMaxWaitMillis())
                    .constraints(relaxedConstraints)
                    .build();

            // 编译（放宽后）规则
            RuleCompiler.CompiledRule compiled = ruleCompiler.compile(relaxedRule);

            // 候选召回（硬约束过滤）
            List<MatchRequest> recalled = recaller.recall(candidates, compiled.filter());
            if (recalled.size() < 2) {
                continue;
            }

            // 组队
            MatchGroup group = composer.compose(recalled, relaxedRule.getTargetTeamSize(), compiled.scoring());
            if (group == null) {
                continue;
            }

            // 固定队预占
            for (Team team : group.getTeams()) {
                if (team.isFixedTeam()) {
                    reservationManager.reserve(team);
                }
            }

            // 战斗服分配
            BattleServer server = serverScheduler.allocate(group, servers, group.getPlayers().size());

            // 生成对局票
            MatchTicket ticket = MatchTicket.builder()
                    .ticketId(UUID.randomUUID().toString())
                    .game(first.getGame())
                    .mode(first.getMode())
                    .groups(List.of(group))
                    .server(server)
                    .ruleVersion(rule.getVersion())
                    .decisionLog(buildDecisionLog(recalled, group, rule, maxWait, relaxedConstraints))
                    .createdAt(Instant.now())
                    .build();

            tickets.put(ticket.getTicketId(), ticket);
            replayRecorder.record(ticket);
            result.add(ticket);

            // 出池
            for (MatchRequest c : recalled) {
                if (group.getTeams().stream().anyMatch(t -> t.getTeamId().equals(c.getTeam().getTeamId()))) {
                    matchPool.dequeue(c.getRequestId());
                }
            }

            log.info("[Matchmaking] 完成一轮匹配: ticket={}, players={}, server={}",
                    ticket.getTicketId(), group.getPlayers().size(), server == null ? "无" : server.getServerId());
        }

        return result;
    }

    private long waitMillisOf(MatchRequest request) {
        if (request.getEnqueueTime() == null) {
            return 0;
        }
        return Math.max(0, Duration.between(request.getEnqueueTime(), Instant.now()).toMillis());
    }

    private String buildDecisionLog(List<MatchRequest> candidates, MatchGroup group, MatchRule rule,
                                    long maxWait, List<MatchConstraint> relaxedConstraints) {
        StringBuilder sb = new StringBuilder();
        // 放宽状态
        long waitSeconds = maxWait / 1000;
        String relaxStage;
        if (waitSeconds < 10) {
            relaxStage = "无放宽";
        } else if (waitSeconds < 20) {
            relaxStage = "段位范围放宽";
        } else {
            relaxStage = "跨区匹配放宽";
        }
        sb.append("等待=").append(String.format("%.1f", maxWait / 1000.0)).append("s")
                .append(", 放宽阶段=").append(relaxStage)
                .append(", 候选数=").append(candidates.size())
                .append(", 规则版本=").append(rule.getVersion())
                .append(", 组合人数=").append(group.getPlayers().size())
                .append(", 总分=").append(String.format("%.2f", group.getScore()))
                .append(", 评分明细=[");
        for (ScoreItem item : group.getScoreDetail()) {
            sb.append(item.getDimension()).append(":").append(String.format("%.2f", item.getValue())).append(";");
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * 手动注入世界事件/风险信号（供 demo 演示风险隔离）
     */
    public void markRisk(String playerId, int reportCount, double abnormalWinRate, int deviceLinks) {
        riskService.updateRiskTag(playerId, riskService.computeRisk(reportCount, abnormalWinRate, deviceLinks));
    }

    /**
     * 查看匹配池中所有等待中的玩家（含等待时长、段位、风险等，供前端队列详情展示）
     */
    public List<Map<String, Object>> waitingPlayers() {
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Integer> sizes = matchPool.shardSize();
        for (String shardKey : sizes.keySet()) {
            for (MatchRequest r : matchPool.candidates(shardKey)) {
                for (Player p : r.getTeam().getPlayers()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("playerId", p.getPlayerId());
                    m.put("requestId", r.getRequestId());
                    m.put("mmr", p.getMmr());
                    m.put("rankBucket", p.getRankBucket());
                    m.put("region", p.getRegion());
                    m.put("role", p.getRole() == null ? null : p.getRole().name());
                    m.put("device", p.getDevice() == null ? null : p.getDevice().name());
                    m.put("rtt", p.getRtt());
                    m.put("riskLevel", p.getRiskLevel() == null ? "NORMAL" : p.getRiskLevel().name());
                    m.put("waitMillis", waitMillisOf(r));
                    m.put("shardKey", shardKey);
                    result.add(m);
                }
            }
        }
        result.sort((a, b) -> Long.compare((long) b.get("waitMillis"), (long) a.get("waitMillis")));
        return result;
    }

    /**
     * 计算匹配质量 KPI（公平性 + 效率指标）
     */
    public Map<String, Object> qualityMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        // 从已生成对局票计算质量
        List<MatchGroup> allGroups = tickets.values().stream()
                .flatMap(t -> t.getGroups().stream())
                .toList();

        // 平均对局人数
        double avgPlayers = allGroups.stream()
                .mapToInt(g -> g.getPlayers().size())
                .average().orElse(0);
        metrics.put("avgPlayersPerMatch", Math.round(avgPlayers * 10) / 10.0);

        // MMR 平均方差（越低越公平）
        double avgMmrVar = 0;
        if (!allGroups.isEmpty()) {
            double sum = 0;
            for (MatchGroup g : allGroups) {
                List<Player> ps = g.getPlayers();
                double avg = ps.stream().mapToInt(Player::getMmr).average().orElse(0);
                sum += ps.stream().mapToDouble(p -> Math.pow(p.getMmr() - avg, 2)).average().orElse(0);
            }
            avgMmrVar = sum / allGroups.size();
        }
        metrics.put("avgMmrVariance", Math.round(avgMmrVar));

        // 平均等待时长（在池中的玩家）
        double avgWait = waitingPlayers().stream()
                .mapToLong(m -> (long) m.get("waitMillis"))
                .average().orElse(0);
        metrics.put("avgWaitMillis", Math.round(avgWait));

        // 服务器平均利用率
        double avgUtil = servers.stream()
                .mapToDouble(s -> s.getCapacity() == 0 ? 0 : (double) s.getLoad() / s.getCapacity())
                .average().orElse(0);
        metrics.put("serverUtilization", Math.round(avgUtil * 1000) / 10.0);

        // 风险隔离玩家数
        long risky = waitingPlayers().stream()
                .filter(m -> !"NORMAL".equals(m.get("riskLevel")) && !"WATCH".equals(m.get("riskLevel")))
                .count();
        metrics.put("isolatedPlayers", risky);

        // 固定队预占数
        metrics.put("activeReservations", reservationManager.count());

        metrics.put("totalTickets", tickets.size());
        metrics.put("poolPlayers", waitingPlayers().size());

        return metrics;
    }

    /**
     * 一致性哈希分片路由展示 —— 将各分片键映射到虚拟节点
     */
    public List<Map<String, Object>> shardRouting() {
        ConsistentHashSharder sharder = new ConsistentHashSharder(
                List.of("node-a", "node-b", "node-c", "node-d"), 40);
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Integer> sizes = matchPool.shardSize();
        for (String shardKey : sizes.keySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("shardKey", shardKey);
            m.put("node", sharder.nodeOf(shardKey));
            m.put("count", sizes.get(shardKey));
            result.add(m);
        }
        return result;
    }

    /**
     * 批量注入演示玩家（供前端"玩家模拟器"调用）
     */
    public Map<String, Object> injectPlayers(int count, int rankBucket, String device, String region) {
        java.util.Random random = new java.util.Random();
        Device dev = "console".equalsIgnoreCase(device) ? Device.CONSOLE : Device.PC;
        Role[] roles = {Role.TANK, Role.DPS, Role.SUPPORT, Role.FLEX};
        int injected = 0;
        for (int i = 0; i < count; i++) {
            Player player = Player.builder()
                    .playerId("player-" + (System.currentTimeMillis() % 100000) + "-" + i)
                    .mmr(rankBucket * 100 + random.nextInt(50))
                    .region(region)
                    .rankBucket(rankBucket)
                    .device(dev)
                    .role(roles[random.nextInt(roles.length)])
                    .creditLevel(80 + random.nextInt(20))
                    .rtt(20 + random.nextInt(40))
                    .build();
            Team team = Team.builder()
                    .teamId("team-" + player.getPlayerId())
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
            enqueue(request);
            injected++;
        }
        log.info("[Matchmaking] 批量注入 {} 名演示玩家（bucket={}, device={}, region={}）",
                injected, rankBucket, device, region);
        return Map.of("success", true, "injected", injected);
    }

    public MatchPool getMatchPool() {
        return matchPool;
    }

    public List<BattleServer> getServers() {
        return servers;
    }

    public Map<String, MatchTicket> getTickets() {
        return tickets;
    }

    public MatchReplayRecorder getReplayRecorder() {
        return replayRecorder;
    }

    public RiskIsolationService getRiskService() {
        return riskService;
    }

    public RuleRepository getRuleRepository() {
        return ruleRepository;
    }
}
