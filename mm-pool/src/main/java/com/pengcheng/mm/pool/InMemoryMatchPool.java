package com.pengcheng.mm.pool;

import com.pengcheng.mm.model.MatchRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * 内存版匹配池 —— 单实例 + 本地跳表候选池
 * <p>分片键 = game:mode:region:rankBucket，本地用跳表维护等待时间有序的候选</p>
 */
public class InMemoryMatchPool implements MatchPool {

    private final Map<String, MatchRequest> requestIndex = new ConcurrentHashMap<>();
    private final Map<String, ConcurrentSkipListMap<Long, MatchRequest>> shards = new ConcurrentHashMap<>();

    @Override
    public void enqueue(MatchRequest request) {
        requestIndex.put(request.getRequestId(), request);
        String shardKey = shardKeyOf(request);
        ConcurrentSkipListMap<Long, MatchRequest> shard =
                shards.computeIfAbsent(shardKey, k -> new ConcurrentSkipListMap<>());
        // 以入队时间戳排序
        shard.put(request.getEnqueueTime().toEpochMilli() * 1000 + request.getRequestId().hashCode() % 1000,
                request);
    }

    @Override
    public void dequeue(String requestId) {
        MatchRequest request = requestIndex.remove(requestId);
        if (request != null) {
            String shardKey = shardKeyOf(request);
            ConcurrentSkipListMap<Long, MatchRequest> shard = shards.get(shardKey);
            if (shard != null) {
                shard.values().removeIf(r -> r.getRequestId().equals(requestId));
            }
        }
    }

    @Override
    public List<MatchRequest> candidates(String shardKey) {
        ConcurrentSkipListMap<Long, MatchRequest> shard = shards.get(shardKey);
        if (shard == null) {
            return List.of();
        }
        return new ArrayList<>(shard.values());
    }

    @Override
    public String shardKeyOf(MatchRequest request) {
        // 以队伍中第一个玩家的段位桶作为 rankBucket
        int rankBucket = request.getTeam().getPlayers().stream()
                .findFirst()
                .map(p -> p.getRankBucket())
                .orElse(0);
        return request.getGame() + ":" + request.getMode() + ":" + request.getRegion() + ":" + rankBucket;
    }

    @Override
    public Map<String, Integer> shardSize() {
        Map<String, Integer> sizes = new ConcurrentHashMap<>();
        shards.forEach((k, v) -> sizes.put(k, v.size()));
        return sizes;
    }
}
