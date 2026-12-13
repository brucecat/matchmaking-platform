package com.pengcheng.mm.model;

import com.pengcheng.mm.enums.Device;
import com.pengcheng.mm.enums.RiskLevel;
import com.pengcheng.mm.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 玩家
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Player {

    /** 玩家 ID */
    private String playerId;

    /** 段位分（MMR） */
    private int mmr;

    /** 网络区域 */
    private String region;

    /** 段位桶 */
    private int rankBucket;

    /** 输入设备 */
    private Device device;

    /** 角色位置 */
    private Role role;

    /** 信用等级 */
    private int creditLevel;

    /** 风险等级 */
    private RiskLevel riskLevel;

    /** 网络延迟 RTT（毫秒） */
    private int rtt;
}
