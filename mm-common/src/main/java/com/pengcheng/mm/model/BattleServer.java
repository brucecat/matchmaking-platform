package com.pengcheng.mm.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 战斗服实例
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BattleServer {

    /** 服务器 ID */
    private String serverId;

    /** 机房/区域 */
    private String region;

    /** 当前负载（已用对局槽位） */
    private int load;

    /** 容量（总对局槽位） */
    private int capacity;

    /** 玩法资源规格 */
    private String spec;

    /** 是否预热实例 */
    private boolean preWarmed;

    public int remainingSlots() {
        return capacity - load;
    }

    public boolean canHost(int requiredSlots) {
        return remainingSlots() >= requiredSlots;
    }
}
