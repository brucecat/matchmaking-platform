package com.pengcheng.mm.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 最小费用流单元测试
 */
class MinCostFlowTest {

    @Test
    void testSimpleMinCostFlow() {
        // 源点 0 -> 玩家 1,2 -> 汇点 3
        // 0->1 容量1 费用100, 0->2 容量1 费用50, 1->3 容量1 费用0, 2->3 容量1 费用0
        MinCostFlow mcf = new MinCostFlow(4);
        mcf.addEdge(0, 1, 1, 100);
        mcf.addEdge(0, 2, 1, 50);
        mcf.addEdge(1, 3, 1, 0);
        mcf.addEdge(2, 3, 1, 0);

        long cost = mcf.minCost(0, 3, 1);
        // 最小费用应走 2->3（费用50）
        assertEquals(50, cost);
    }

    @Test
    void testMinCostFlowPrefersCheaperPath() {
        // 两个可选路径，应选费用更低者
        MinCostFlow mcf = new MinCostFlow(4);
        mcf.addEdge(0, 1, 2, 10);
        mcf.addEdge(0, 2, 2, 5);
        mcf.addEdge(1, 3, 2, 0);
        mcf.addEdge(2, 3, 2, 0);

        long cost = mcf.minCost(0, 3, 2);
        // 全部流量走费用更低的 0->2->3
        assertEquals(10, cost);
    }
}
