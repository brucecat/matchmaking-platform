<template>
  <el-container class="layout">
    <el-header class="header">
      <h1>智能匹配与对局编排平台</h1>
      <span class="subtitle">多人竞技匹配与对局编排 Demo · Spring Boot 3 + 最小费用流 + 一致性哈希</span>
    </el-header>

    <el-main>
      <!-- 顶部统计卡片 -->
      <el-row :gutter="16" class="stats-row">
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat">
              <div class="stat-value">{{ poolTotal }}</div>
              <div class="stat-label">匹配池玩家数</div>
            </div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat">
              <div class="stat-value">{{ tickets.length }}</div>
              <div class="stat-label">已生成对局票</div>
            </div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat">
              <div class="stat-value">{{ servers.filter(s => s.load > 0).length }}</div>
              <div class="stat-label">活跃战斗服</div>
            </div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover">
            <div class="stat">
              <div class="stat-value">{{ replayEvents.length }}</div>
              <div class="stat-label">决策回放事件</div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <!-- 匹配池分片 -->
        <el-col :span="12">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <span>匹配池分片分布</span>
                <el-button size="small" type="primary" @click="refresh">刷新</el-button>
              </div>
            </template>
            <el-table :data="poolList" size="small" max-height="300">
              <el-table-column prop="shardKey" label="分片键 (game:mode:region:bucket)" />
              <el-table-column prop="count" label="候选数" width="100">
                <template #default="{ row }">
                  <el-tag :type="row.count > 0 ? 'success' : 'info'">{{ row.count }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-col>

        <!-- 战斗服 -->
        <el-col :span="12">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <span>战斗服实例（装箱调度）</span>
                <el-tag size="small" type="warning">Best-Fit Decreasing</el-tag>
              </div>
            </template>
            <el-table :data="servers" size="small" max-height="300">
              <el-table-column prop="serverId" label="服务器" width="100" />
              <el-table-column prop="region" label="区域" width="100" />
              <el-table-column label="负载" width="200">
                <template #default="{ row }">
                  <el-progress :percentage="Math.round(row.load / row.capacity * 100)" :status="row.load >= row.capacity ? 'exception' : ''" />
                </template>
              </el-table-column>
              <el-table-column label="预热" width="80">
                <template #default="{ row }">
                  <el-tag :type="row.preWarmed ? 'success' : 'info'" size="small">{{ row.preWarmed ? '是' : '否' }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16" style="margin-top: 16px">
        <!-- 对局票 -->
        <el-col :span="24">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <span>对局票与决策回放</span>
                <el-button size="small" type="success" @click="tick">手动触发一轮调度</el-button>
              </div>
            </template>
            <el-table :data="tickets" size="small" max-height="320">
              <el-table-column prop="ticketId" label="对局票 ID" width="280" />
              <el-table-column prop="mode" label="玩法" width="100" />
              <el-table-column label="人数" width="80">
                <template #default="{ row }">{{ row.groups[0]?.players?.length ?? 0 }}</template>
              </el-table-column>
              <el-table-column label="战斗服" width="120">
                <template #default="{ row }">
                  <el-tag v-if="row.server" type="success" size="small">{{ row.server.serverId }}</el-tag>
                  <el-tag v-else type="info" size="small">待分配</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="ruleVersion" label="规则版本" width="100" />
              <el-table-column prop="decisionLog" label="决策日志（回放）" />
            </el-table>
          </el-card>
        </el-col>
      </el-row>
    </el-main>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import axios from 'axios'

const pool = ref({})
const tickets = ref([])
const servers = ref([])
const replayEvents = ref([])
let timer = null

const poolTotal = computed(() => Object.values(pool.value).reduce((a, b) => a + b, 0))
const poolList = computed(() =>
  Object.entries(pool.value).map(([shardKey, count]) => ({ shardKey, count }))
)

async function refresh() {
  try {
    const [p, t, s, r] = await Promise.all([
      axios.get('/api/v1/match/pool'),
      axios.get('/api/v1/match/tickets'),
      axios.get('/api/v1/servers'),
      axios.get('/api/v1/replay/events')
    ])
    pool.value = p.data
    tickets.value = t.data
    servers.value = s.data
    replayEvents.value = r.data
  } catch (e) {
    console.error('刷新失败', e)
  }
}

async function tick() {
  await axios.post('/api/v1/match/tick')
  await refresh()
}

onMounted(() => {
  refresh()
  timer = setInterval(refresh, 3000)
})

onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.layout { height: 100vh; }
.header {
  display: flex;
  align-items: center;
  gap: 16px;
  border-bottom: 1px solid #ebeef5;
  background: #fff;
}
.header h1 { font-size: 20px; margin: 0; }
.subtitle { color: #909399; font-size: 13px; }
.stats-row { margin-bottom: 16px; }
.stat { text-align: center; padding: 8px 0; }
.stat-value { font-size: 28px; font-weight: 600; color: #409eff; }
.stat-label { color: #909399; font-size: 13px; margin-top: 4px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>
