package com.pengcheng.mm.pool;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 一致性哈希分片器测试
 */
class ConsistentHashSharderTest {

    @Test
    void testShardDistributionStable() {
        ConsistentHashSharder sharder = new ConsistentHashSharder(List.of("node-1", "node-2", "node-3"), 100);

        String node1 = sharder.nodeOf("arena:ranked:cn-east:10");
        String node2 = sharder.nodeOf("arena:ranked:cn-east:10");
        // 相同键映射到相同节点
        assertEquals(node1, node2);
        assertNotNull(node1);
    }

    @Test
    void testShardRecoversOnNodeRemoval() {
        ConsistentHashSharder before = new ConsistentHashSharder(List.of("node-1", "node-2", "node-3"), 100);
        String shardKey = "arena:ranked:cn-south:12";
        String originalNode = before.nodeOf(shardKey);

        // 模拟节点故障，只剩两个节点
        ConsistentHashSharder after = new ConsistentHashSharder(List.of("node-1", "node-2"), 100);
        String newNode = after.nodeOf(shardKey);

        // 分片应被迁移到存活的节点上
        assertNotNull(newNode);
        assertFalse(newNode.equals("node-3"));
    }
}
