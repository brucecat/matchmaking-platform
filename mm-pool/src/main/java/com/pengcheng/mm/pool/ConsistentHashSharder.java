package com.pengcheng.mm.pool;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * 一致性哈希分片器 —— 解决模式/段位热点
 * <p>将分片键映射到虚拟节点，节点增减时只迁移少量分片</p>
 */
public class ConsistentHashSharder {

    /** 每个物理节点的虚拟节点数 */
    private final int virtualNodes;
    private final SortedMap<Long, String> ring = new TreeMap<>();

    public ConsistentHashSharder(List<String> physicalNodes, int virtualNodes) {
        this.virtualNodes = virtualNodes;
        for (String node : physicalNodes) {
            addNode(node);
        }
    }

    private void addNode(String node) {
        for (int i = 0; i < virtualNodes; i++) {
            long hash = hash(node + "#" + i);
            ring.put(hash, node);
        }
    }

    /**
     * 计算分片键所属节点
     */
    public String nodeOf(String shardKey) {
        if (ring.isEmpty()) {
            return null;
        }
        long hash = hash(shardKey);
        SortedMap<Long, String> tail = ring.tailMap(hash);
        Long key = tail.isEmpty() ? ring.firstKey() : tail.firstKey();
        return ring.get(key);
    }

    private long hash(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(key.getBytes(StandardCharsets.UTF_8));
            // 取前 8 字节构造 long，用低 32 位做一致性哈希（避免负数用绝对值）
            long h = 0;
            for (int i = 0; i < 8; i++) {
                h = (h << 8) | (digest[i] & 0xff);
            }
            return h;
        } catch (Exception e) {
            return key.hashCode();
        }
    }
}
