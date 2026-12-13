package com.pengcheng.mm.replay;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pengcheng.mm.model.MatchTicket;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 匹配决策回放 —— 记录候选集、规则版本、评分明细、最终组合
 * <p>支持离线重放：用历史排队流量重新执行新旧策略，对比指标</p>
 */
public class MatchReplayRecorder {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ConcurrentLinkedQueue<ReplayEvent> events = new ConcurrentLinkedQueue<>();

    /**
     * 记录一次匹配决策
     */
    public void record(MatchTicket ticket) {
        ReplayEvent event = new ReplayEvent(
                ticket.getTicketId(),
                ticket.getRuleVersion(),
                ticket.getDecisionLog(),
                System.currentTimeMillis()
        );
        events.add(event);
    }

    /**
     * 序列化决策日志为 JSON（供 Kafka 发送 / 持久化）
     */
    public String toJson(ReplayEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("回放事件序列化失败", e);
        }
    }

    /**
     * 获取所有回放事件（供离线对比）
     */
    public List<ReplayEvent> allEvents() {
        return new ArrayList<>(events);
    }

    /**
     * 回放事件
     */
    public record ReplayEvent(String ticketId, String ruleVersion, String decisionLog, long timestamp) {
    }
}
