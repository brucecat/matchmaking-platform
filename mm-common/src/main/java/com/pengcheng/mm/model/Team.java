package com.pengcheng.mm.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 固定队 —— 匹配过程中作为不可拆分的超节点
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Team {

    /** 队伍 ID */
    private String teamId;

    /** 队伍成员 */
    private List<Player> players;

    /** 队伍规模 */
    private int teamSize;

    /** 玩法模式 */
    private String mode;

    public boolean isFixedTeam() {
        return players != null && players.size() > 1;
    }
}
