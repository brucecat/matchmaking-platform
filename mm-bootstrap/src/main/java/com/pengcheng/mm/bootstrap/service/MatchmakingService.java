package com.pengcheng.mm.bootstrap.service;

import com.pengcheng.mm.enums.MatchStatus;
import com.pengcheng.mm.match.ConstraintRelaxer;
import com.pengcheng.mm.match.TeamComposer;
import com.pengcheng.mm.match.TeamReservationManager;
import com.pengcheng.mm.model.*;
import com.pengcheng.mm.pool.CandidateRecaller;
import com.pengcheng.mm.pool.InMemoryMatchPool;
import com.pengcheng.mm.pool.MatchPool;
import com.pengcheng.mm.replay.MatchReplayRecorder;
import com.pengcheng.mm.risk.RiskIsolationService;
import com.pengcheng.mm.rule.InMemoryRuleRepository;
import com.pengcheng.mm.rule.RuleCompiler;
import com.pengcheng.mm.rule.RuleRepository;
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

            // 编译规则
            RuleCompiler.CompiledRule compiled = ruleCompiler.compile(rule);

            // 候选召回（硬约束过滤）
            List<MatchRequest> recalled = recaller.recall(candidates, compiled.filter());
            if (recalled.size() < 2) {
                continue;
            }

            // 组队
            MatchGroup group = composer.compose(recalled, rule.getTargetTeamSize(), compiled.scoring());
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
                    .decisionLog(buildDecisionLog(recalled, group, rule))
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

    private String buildDecisionLog(List<MatchRequest> candidates, MatchGroup group, MatchRule rule) {
        StringBuilder sb = new StringBuilder();
        sb.append("候选数=").append(candidates.size())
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
