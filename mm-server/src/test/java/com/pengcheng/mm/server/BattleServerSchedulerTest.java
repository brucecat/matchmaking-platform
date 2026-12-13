package com.pengcheng.mm.server;

import com.pengcheng.mm.model.BattleServer;
import com.pengcheng.mm.model.MatchGroup;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 战斗服装箱调度测试
 */
class BattleServerSchedulerTest {

    @Test
    void testBestFitDecreasing() {
        BattleServerScheduler scheduler = new BattleServerScheduler();

        List<BattleServer> servers = new ArrayList<>();
        servers.add(BattleServer.builder().serverId("s1").region("cn-east").load(2).capacity(10)
                .spec("standard").preWarmed(true).build()); // 剩余8
        servers.add(BattleServer.builder().serverId("s2").region("cn-east").load(0).capacity(10)
                .spec("standard").preWarmed(true).build()); // 剩余10
        servers.add(BattleServer.builder().serverId("s3").region("cn-east").load(6).capacity(10)
                .spec("standard").preWarmed(true).build()); // 剩余4

        MatchGroup group = MatchGroup.builder().groupId("g1").build();

        // 需要 4 个槽位，应选 s3（剩余4，Best-Fit，最小剩余容量）
        BattleServer allocated = scheduler.allocate(group, servers, 4);
        assertNotNull(allocated);
        assertEquals("s3", allocated.getServerId());
        assertEquals(10, allocated.getLoad()); // 6+4
    }

    @Test
    void testNoAvailableServer() {
        BattleServerScheduler scheduler = new BattleServerScheduler();
        List<BattleServer> servers = List.of(
                BattleServer.builder().serverId("s1").region("cn-east").load(9).capacity(10)
                        .spec("standard").preWarmed(true).build()
        );
        MatchGroup group = MatchGroup.builder().groupId("g1").build();
        BattleServer allocated = scheduler.allocate(group, servers, 5);
        assertNull(allocated); // 剩余1，不够5
    }
}
