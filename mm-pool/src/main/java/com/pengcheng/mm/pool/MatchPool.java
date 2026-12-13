package com.pengcheng.mm.pool;

import com.pengcheng.mm.model.MatchRequest;

/**
 * 匹配池 —— 按 game+mode+region+rankBucket 分片，节点本地维护候选池
 */
public interface MatchPool {

    /**
     * 玩家入池
     */
    void enqueue(MatchRequest request);

    /**
     * 玩家取消/出池
     */
    void dequeue(String requestId);

    /**
     * 获取指定分片的候选（用于组队）
     *
     * @param shardKey 分片键（game:mode:region:rankBucket）
     */
    java.util.List<MatchRequest> candidates(String shardKey);

    /**
     * 计算请求所属分片键
     */
    String shardKeyOf(MatchRequest request);

    /**
     * 查看所有分片的候选数量（监控用）
     */
    java.util.Map<String, Integer> shardSize();
}
