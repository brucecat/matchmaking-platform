package com.pengcheng.mm.bootstrap.controller;

import com.pengcheng.mm.bootstrap.service.MatchmakingService;
import com.pengcheng.mm.model.*;
import com.pengcheng.mm.replay.MatchReplayRecorder;
import com.pengcheng.mm.rule.RuleDslParser;
import com.pengcheng.mm.rule.model.MatchRule;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 匹配与对局编排 REST API
 */
@RestController
@RequestMapping("/api/v1")
public class MatchController {

    private final MatchmakingService service;
    private final RuleDslParser ruleDslParser = new RuleDslParser();

    public MatchController(MatchmakingService service) {
        this.service = service;
    }

    /** 发起匹配 */
    @PostMapping("/match/request")
    public MatchRequest request(@RequestBody MatchRequest request) {
        return service.enqueue(request);
    }

    /** 取消匹配 */
    @PostMapping("/match/cancel")
    public Map<String, Object> cancel(@RequestParam String requestId) {
        service.cancel(requestId);
        return Map.of("success", true);
    }

    /** 查看匹配池状态 */
    @GetMapping("/match/pool")
    public Map<String, Integer> pool() {
        return service.getMatchPool().shardSize();
    }

    /** 触发一轮匹配调度 */
    @PostMapping("/match/tick")
    public List<MatchTicket> tick() {
        return service.tick();
    }

    /** 对局票列表 */
    @GetMapping("/match/tickets")
    public List<MatchTicket> tickets() {
        return service.getTickets().values().stream().toList();
    }

    /** 查看决策明细 */
    @GetMapping("/match/tickets/{id}/decision")
    public MatchTicket decision(@PathVariable String id) {
        return service.getTickets().get(id);
    }

    /** 战斗服列表 */
    @GetMapping("/servers")
    public List<BattleServer> servers() {
        return service.getServers();
    }

    /** 上传/更新规则 DSL */
    @PostMapping("/rules")
    public MatchRule uploadRule(@RequestBody String dsl) {
        MatchRule rule = ruleDslParser.parse(dsl);
        service.registerRule(rule);
        return rule;
    }

    /** 标记风险玩家（演示风险隔离） */
    @PostMapping("/risk/mark")
    public Map<String, Object> markRisk(@RequestBody Map<String, Object> body) {
        String playerId = (String) body.get("playerId");
        int reports = ((Number) body.getOrDefault("reportCount", 0)).intValue();
        double winRate = ((Number) body.getOrDefault("abnormalWinRate", 0)).doubleValue();
        int deviceLinks = ((Number) body.getOrDefault("deviceLinks", 0)).intValue();
        service.markRisk(playerId, reports, winRate, deviceLinks);
        return Map.of("success", true);
    }

    /** 回放事件 */
    @GetMapping("/replay/events")
    public List<MatchReplayRecorder.ReplayEvent> replayEvents() {
        return service.getReplayRecorder().allEvents();
    }
}
