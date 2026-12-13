package com.pengcheng.mm.pool;

import com.pengcheng.mm.model.MatchRequest;
import com.pengcheng.mm.rule.CandidateFilter;

import java.util.ArrayList;
import java.util.List;

/**
 * 候选召回器 —— 从匹配池中按硬约束过滤出候选
 * <p>倒排索引简化版：按 shardKey 已做粗粒度索引，此处再做硬约束精筛</p>
 */
public class CandidateRecaller {

    /**
     * 从候选列表中召回满足硬约束的候选
     *
     * @param candidates 分片内候选
     * @param filter     硬约束过滤器
     */
    public List<MatchRequest> recall(List<MatchRequest> candidates, CandidateFilter filter) {
        List<MatchRequest> result = new ArrayList<>();
        for (MatchRequest c : candidates) {
            if (filter.accept(c.getTeam())) {
                result.add(c);
            }
        }
        return result;
    }

    /**
     * 召回与目标队伍可匹配的候选（两队间硬约束）
     */
    public List<MatchRequest> recallCompatible(MatchRequest target, List<MatchRequest> candidates,
                                               CandidateFilter filter) {
        List<MatchRequest> result = new ArrayList<>();
        for (MatchRequest c : candidates) {
            if (c.getRequestId().equals(target.getRequestId())) {
                continue;
            }
            if (filter.acceptBetween(target.getTeam(), c.getTeam())) {
                result.add(c);
            }
        }
        return result;
    }
}
