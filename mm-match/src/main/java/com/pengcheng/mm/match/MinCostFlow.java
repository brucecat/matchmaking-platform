package com.pengcheng.mm.match;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 最小费用流（Min-Cost Max-Flow，SPFA 增广）
 * <p>用于多目标队伍组合：把玩家建模为节点，费用函数综合 MMR 差、组队补偿、角色缺口、RTT、等待时长</p>
 */
public class MinCostFlow {

    private int n;
    private List<int[]>[] graph;
    private long[] dist;
    private int[] preEdge;
    private int[] preNode;
    private boolean[] inQueue;

    @SuppressWarnings("unchecked")
    public MinCostFlow(int nodeCount) {
        this.n = nodeCount;
        this.graph = new List[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            graph[i] = new ArrayList<>();
        }
        this.dist = new long[nodeCount];
        this.preEdge = new int[nodeCount];
        this.preNode = new int[nodeCount];
        this.inQueue = new boolean[nodeCount];
    }

    /**
     * 添加有向边
     *
     * @param from     起点
     * @param to       终点
     * @param capacity 容量
     * @param cost     单位费用（放大 1000 倍保持整数精度）
     */
    public void addEdge(int from, int to, int capacity, long cost) {
        graph[from].add(new int[]{to, capacity, graph[to].size(), (int) cost});
        graph[to].add(new int[]{from, 0, graph[from].size() - 1, -(int) cost});
    }

    /**
     * 计算最小费用最大流
     *
     * @param source 源点
     * @param sink   汇点
     * @param flow   目标流量
     * @return 最小总费用（真实值 = 返回值 / 1000）
     */
    public long minCost(int source, int sink, int flow) {
        long totalCost = 0;
        int remaining = flow;

        while (remaining > 0) {
            Arrays.fill(dist, Long.MAX_VALUE);
            Arrays.fill(preEdge, -1);
            Arrays.fill(preNode, -1);
            Arrays.fill(inQueue, false);

            java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
            dist[source] = 0;
            queue.add(source);
            inQueue[source] = true;

            while (!queue.isEmpty()) {
                int u = queue.poll();
                inQueue[u] = false;
                for (int i = 0; i < graph[u].size(); i++) {
                    int[] e = graph[u].get(i);
                    int v = e[0];
                    int cap = e[1];
                    int cost = e[3];
                    if (cap > 0 && dist[v] > dist[u] + cost) {
                        dist[v] = dist[u] + cost;
                        preEdge[v] = i;
                        preNode[v] = u;
                        if (!inQueue[v]) {
                            queue.add(v);
                            inQueue[v] = true;
                        }
                    }
                }
            }

            if (dist[sink] == Long.MAX_VALUE) {
                break; // 无法继续增广
            }

            // 沿增广路找到最小容量
            int bottleneck = Integer.MAX_VALUE;
            for (int v = sink; v != source; v = preNode[v]) {
                int u = preNode[v];
                int[] e = graph[u].get(preEdge[v]);
                bottleneck = Math.min(bottleneck, e[1]);
            }
            bottleneck = Math.min(bottleneck, remaining);

            // 增广
            for (int v = sink; v != source; v = preNode[v]) {
                int u = preNode[v];
                int[] e = graph[u].get(preEdge[v]);
                e[1] -= bottleneck;
                graph[v].get(e[2])[1] += bottleneck;
            }

            totalCost += dist[sink] * bottleneck;
            remaining -= bottleneck;
        }

        return totalCost;
    }
}
