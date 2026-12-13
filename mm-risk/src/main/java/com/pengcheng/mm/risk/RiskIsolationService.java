package com.pengcheng.mm.risk;

import com.pengcheng.mm.enums.RiskLevel;
import com.pengcheng.mm.model.Player;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 风险玩家隔离 —— 风险标签作为不可跨越约束
 * <p>标签异步更新后只迁移对应玩家，不重建候选池</p>
 */
public class RiskIsolationService {

    private final Map<String, RiskLevel> riskTags = new ConcurrentHashMap<>();

    /**
     * 更新玩家风险标签（异步计算后回调）
     */
    public void updateRiskTag(String playerId, RiskLevel level) {
        riskTags.put(playerId, level);
    }

    /**
     * 获取玩家风险等级（未标记默认 NORMAL）
     */
    public RiskLevel riskLevelOf(String playerId) {
        return riskTags.getOrDefault(playerId, RiskLevel.NORMAL);
    }

    /**
     * 判断玩家是否应被隔离（高风险/黑名单）
     */
    public boolean shouldIsolate(String playerId) {
        RiskLevel level = riskLevelOf(playerId);
        return level == RiskLevel.HIGH || level == RiskLevel.BLACK;
    }

    /**
     * 应用风险标签到玩家（供匹配引擎入池时调用）
     */
    public Player applyRiskTag(Player player) {
        RiskLevel level = riskLevelOf(player.getPlayerId());
        player.setRiskLevel(level);
        return player;
    }

    /**
     * 模拟异步风险计算：根据异常行为信号（举报数、异常胜率、设备关联）打分
     */
    public RiskLevel computeRisk(int reportCount, double abnormalWinRate, int deviceLinks) {
        double score = reportCount * 10 + abnormalWinRate * 50 + deviceLinks * 20;
        if (score >= 100) {
            return RiskLevel.BLACK;
        } else if (score >= 60) {
            return RiskLevel.HIGH;
        } else if (score >= 30) {
            return RiskLevel.WATCH;
        }
        return RiskLevel.NORMAL;
    }
}
