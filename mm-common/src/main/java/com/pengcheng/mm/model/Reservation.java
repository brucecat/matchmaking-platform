package com.pengcheng.mm.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * 固定队预占 —— 一次性预占全部席位
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Reservation {

    /** 预占 ID */
    private String reservationId;

    /** 队伍 ID */
    private String teamId;

    /** 预占席位（玩家 ID 列表） */
    private List<String> seats;

    /** 租约过期时间 */
    private Instant leaseExpireAt;

    /** 队伍版本号（CAS 校验） */
    private long version;
}
