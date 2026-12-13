package com.pengcheng.mm.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * 对局票 —— 匹配完成后的最终产物
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchTicket {

    /** 对局票 ID */
    private String ticketId;

    /** 游戏/玩法 */
    private String game;
    private String mode;

    /** 匹配队伍组合 */
    private List<MatchGroup> groups;

    /** 分配的战斗服 */
    private BattleServer server;

    /** 规则版本 */
    private String ruleVersion;

    /** 决策日志（回放用） */
    private String decisionLog;

    /** 创建时间 */
    private Instant createdAt;
}
