package com.pengcheng.mm.model;

import com.pengcheng.mm.enums.MatchStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 匹配请求
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchRequest {

    /** 请求 ID */
    private String requestId;

    /** 游戏 */
    private String game;

    /** 玩法模式 */
    private String mode;

    /** 网络区域 */
    private String region;

    /** 固定队（单人则 teamSize=1） */
    private Team team;

    /** 入队时间 */
    private Instant enqueueTime;

    /** 规则版本 */
    private String ruleVersion;

    /** 状态 */
    private MatchStatus status;

    /** 等待时长（毫秒） */
    private long waitMillis;
}
