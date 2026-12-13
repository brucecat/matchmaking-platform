package com.pengcheng.mm.match;

import com.pengcheng.mm.model.Reservation;
import com.pengcheng.mm.model.Team;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 固定队原子预占 —— 一次性预占全部席位
 * <p>固定队作为不可拆分超节点，reservation_id + 租约 + CAS 版本校验</p>
 */
public class TeamReservationManager {

    private final Map<String, Reservation> reservations = new ConcurrentHashMap<>();
    private final Map<String, Long> teamVersions = new ConcurrentHashMap<>();
    private final Duration leaseDuration;

    public TeamReservationManager(Duration leaseDuration) {
        this.leaseDuration = leaseDuration;
    }

    /**
     * 原子预占固定队全部席位
     *
     * @param team 固定队
     * @return 预占结果
     */
    public Reservation reserve(Team team) {
        String teamId = team.getTeamId();
        long version = teamVersions.merge(teamId, 1L, Long::sum);

        Reservation reservation = Reservation.builder()
                .reservationId(UUID.randomUUID().toString())
                .teamId(teamId)
                .seats(team.getPlayers().stream().map(p -> p.getPlayerId()).toList())
                .leaseExpireAt(Instant.now().plus(leaseDuration))
                .version(version)
                .build();

        reservations.put(teamId, reservation);
        return reservation;
    }

    /**
     * CAS 校验队伍版本并释放预占
     *
     * @param teamId  队伍 ID
     * @param version 期望版本
     * @return true 表示释放成功
     */
    public boolean release(String teamId, long version) {
        Reservation r = reservations.get(teamId);
        if (r == null) {
            return false;
        }
        if (r.getVersion() != version) {
            return false; // 版本不一致，说明队伍已变化
        }
        reservations.remove(teamId);
        return true;
    }

    /**
     * 校验预占是否仍有效（未过期）
     */
    public boolean isValid(String teamId) {
        Reservation r = reservations.get(teamId);
        return r != null && r.getLeaseExpireAt().isAfter(Instant.now());
    }

    /**
     * 获取当前预占
     */
    public Reservation get(String teamId) {
        return reservations.get(teamId);
    }

    /**
     * 当前预占数量
     */
    public int count() {
        return reservations.size();
    }
}
