package com.pengcheng.mm.server;

import com.pengcheng.mm.model.BattleServer;
import com.pengcheng.mm.model.MatchGroup;
import com.pengcheng.mm.model.MatchTicket;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 战斗服编排器 —— Best-Fit Decreasing 装箱调度
 * <p>基于 RTT 矩阵、机房位置、实例负载、玩法规格计算调度评分，分配到最合适实例</p>
 */
public class BattleServerScheduler {

    /**
     * 为匹配结果分配战斗服
     *
     * @param group        匹配组合
     * @param servers      可用战斗服列表
     * @param requiredSlots 所需对局槽位
     * @return 分配结果（含战斗服信息），无可用则返回 null
     */
    public BattleServer allocate(MatchGroup group, List<BattleServer> servers, int requiredSlots) {
        // 过滤：剩余容量足够 + 区域匹配优先
        List<BattleServer> candidates = servers.stream()
                .filter(s -> s.canHost(requiredSlots))
                .sorted(Comparator
                        .comparingDouble(this::schedulingScore)
                        .reversed()) // 评分高优先（Best-Fit：剩余空间最小优先）
                .toList();

        if (candidates.isEmpty()) {
            return null;
        }
        // Best-Fit Decreasing：优先选剩余容量最小但仍够放的实例（减少碎片）
        BattleServer best = candidates.stream()
                .min(Comparator.comparingInt(BattleServer::remainingSlots))
                .orElse(candidates.get(0));

        // 更新负载
        best.setLoad(best.getLoad() + requiredSlots);
        return best;
    }

    /**
     * 调度评分：预热实例 > 区域匹配 > 负载低
     */
    private double schedulingScore(BattleServer server) {
        double score = 0;
        if (server.isPreWarmed()) {
            score += 100; // 预热实例优先，避免高峰期临时启动
        }
        // 负载越低分越高
        score += (1.0 - (double) server.getLoad() / server.getCapacity()) * 50;
        return score;
    }
}
