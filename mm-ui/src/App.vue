<template>
  <div class="mm-app">
    <!-- 顶部 -->
    <header class="topbar">
      <div class="brand">
        <span class="brand-icon">⚔</span>
        <span class="brand-name">霜铁竞技场</span>
        <span class="brand-sub">东境军团 · 对战调度中枢</span>
      </div>
      <div class="topbar-right">
        <el-tag size="small" type="warning" effect="dark">最小费用流 + 一致性哈希</el-tag>
        <el-button size="small" type="primary" @click="tick">⚡ 触发一轮调度</el-button>
      </div>
    </header>

    <!-- 开场剧情横幅 -->
    <div class="intro-banner">
      <div class="intro-text">
        <span class="intro-title">边境之战 · 余波</span>
        <span class="intro-desc">三年前的边境之战让东境军团十不存一。如今，霜铁竞技场成了战士证明自己的地方——</span>
        <span class="intro-highlight">你被分配到的每一场对局，都由匹配中枢的算法在幕后精确编排。</span>
      </div>
    </div>

    <main class="mm-main">
      <!-- 匹配质量 KPI -->
      <el-row :gutter="16" class="stats-row">
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ metrics.poolPlayers ?? '—' }}</div><div class="stat-label">在池玩家数</div></div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ metrics.totalTickets ?? tickets.length }}</div><div class="stat-label">已生成对局票</div></div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ fmtWait(metrics.avgWaitMillis) }}</div><div class="stat-label">平均等待时长</div></div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ metrics.avgMmrVariance ?? '—' }}</div><div class="stat-label">MMR 平均方差（越低越公平）</div></div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <!-- 左：玩家模拟器 -->
        <el-col :span="8">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header"><span>🎮 玩家模拟器</span></div>
            </template>
            <div class="simulator">
              <div class="sim-row">
                <label>入池人数</label>
                <el-input-number v-model="sim.count" :min="1" :max="50" size="small" />
              </div>
              <div class="sim-row">
                <label>段位桶</label>
                <el-select v-model="sim.rankBucket" size="small">
                  <el-option v-for="b in [12,13,14,15]" :key="b" :label="'段位 ' + b" :value="b" />
                </el-select>
              </div>
              <div class="sim-row">
                <label>设备</label>
                <el-select v-model="sim.device" size="small">
                  <el-option label="键鼠 (PC)" value="pc" />
                  <el-option label="手柄 (Console)" value="console" />
                </el-select>
              </div>
              <div class="sim-row">
                <label>区域</label>
                <el-select v-model="sim.region" size="small">
                  <el-option label="东境 (cn-east)" value="cn-east" />
                  <el-option label="南疆 (cn-south)" value="cn-south" />
                  <el-option label="北境 (cn-north)" value="cn-north" />
                </el-select>
              </div>
              <el-button type="primary" size="small" style="width:100%; margin-top: 12px" @click="inject">注入玩家</el-button>
              <el-divider style="margin: 14px 0" />
              <div class="sim-hint">注入后自动入池，匹配引擎的定时 Tick 会在 3 秒内撮合。可观察不同段位/设备/区域的匹配差异。</div>
            </div>
          </el-card>
        </el-col>

        <!-- 中：分片路由（一致性哈希） -->
        <el-col :span="8">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header">
                <span>🧭 分片路由（一致性哈希）</span>
                <el-tag size="small" type="info">虚拟节点 40</el-tag>
              </div>
            </template>
            <div class="routing-list">
              <div v-for="item in routing" :key="item.shardKey" class="routing-row">
                <div class="routing-key">{{ shardLabel(item.shardKey) }}</div>
                <div class="routing-arrow">→</div>
                <el-tag size="small" :type="nodeType(item.node)">{{ item.node }}</el-tag>
                <div class="routing-count">{{ item.count }} 人</div>
              </div>
              <div v-if="!routing.length" class="empty">暂无分片数据</div>
            </div>
            <div class="node-legend">
              <span v-for="n in ['node-a','node-b','node-c','node-d']" :key="n" class="node-chip" :class="n">{{ n }}</span>
            </div>
          </el-card>
        </el-col>

        <!-- 右：战斗服负载 -->
        <el-col :span="8">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header">
                <span>🖥 战斗服实例（装箱调度）</span>
                <el-tag size="small" type="warning">Best-Fit Decreasing</el-tag>
              </div>
            </template>
            <div class="server-list">
              <div v-for="s in servers" :key="s.serverId" class="server-row">
                <div class="server-name">{{ s.serverId }}</div>
                <div class="server-region">{{ s.region }}</div>
                <div class="server-load">
                  <el-progress :percentage="loadPercent(s)" :status="s.load >= s.capacity ? 'exception' : ''" :stroke-width="14" />
                </div>
                <el-tag :type="s.preWarmed ? 'success' : 'info'" size="small">{{ s.preWarmed ? '预热' : '待命' }}</el-tag>
              </div>
            </div>
            <div class="util-bar">
              <span class="util-label">平均利用率</span>
              <span class="util-value">{{ metrics.serverUtilization ?? '—' }}%</span>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 等待队列 + 对局票/回放 -->
      <el-row :gutter="16" style="margin-top: 16px">
        <!-- 等待队列详情 -->
        <el-col :span="12">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header">
                <span>⏳ 等待队列（{{ queue.length }} 人）</span>
                <el-tag size="small" type="success">等待时长降序</el-tag>
              </div>
            </template>
            <el-table :data="queue.slice(0, 12)" size="small" max-height="300">
              <el-table-column prop="playerId" label="玩家" width="130" />
              <el-table-column prop="mmr" label="MMR" width="70" />
              <el-table-column label="角色" width="70">
                <template #default="{ row }">{{ roleLabel(row.role) }}</template>
              </el-table-column>
              <el-table-column label="设备" width="70">
                <template #default="{ row }">{{ deviceLabel(row.device) }}</template>
              </el-table-column>
              <el-table-column label="等待" width="90">
                <template #default="{ row }">
                  <span :class="['wait-text', row.waitMillis > 20000 ? 'long' : row.waitMillis > 10000 ? 'mid' : '']">{{ fmtWait(row.waitMillis) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="风险" width="80">
                <template #default="{ row }">
                  <el-tag :type="riskType(row.riskLevel)" size="small">{{ riskLabel(row.riskLevel) }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
            <div v-if="!queue.length" class="empty">暂无等待玩家</div>
          </el-card>
        </el-col>

        <!-- 对局票 + 回放时间轴 -->
        <el-col :span="12">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header">
                <span>🎫 对局票与决策回放</span>
                <el-button size="small" type="success" @click="tick">手动调度</el-button>
              </div>
            </template>
            <el-table :data="tickets.slice(-8).reverse()" size="small" max-height="180">
              <el-table-column prop="ticketId" label="对局票 ID" width="150" show-overflow-tooltip />
              <el-table-column label="人数" width="60">
                <template #default="{ row }">{{ row.groups?.[0]?.players?.length ?? 0 }}</template>
              </el-table-column>
              <el-table-column label="战斗服" width="90">
                <template #default="{ row }">
                  <el-tag v-if="row.server" type="success" size="small">{{ row.server.serverId }}</el-tag>
                  <el-tag v-else type="info" size="small">待分配</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="决策日志" show-overflow-tooltip>
                <template #default="{ row }">{{ row.decisionLog }}</template>
              </el-table-column>
            </el-table>

            <div class="replay-title">决策回放时间轴</div>
            <div class="replay-timeline">
              <div v-for="(evt, idx) in replayList" :key="idx" class="replay-item">
                <div class="replay-dot" :class="replayClass(evt)"></div>
                <div class="replay-content">
                  <div class="replay-desc">{{ evt.decisionLog || evt.description || '—' }}</div>
                  <div class="replay-meta">{{ evt.ticketId?.slice(0, 8) }} · {{ evt.ruleVersion }} · {{ fmtTime(evt.timestamp) }}</div>
                </div>
              </div>
              <div v-if="!replayList.length" class="empty">暂无回放事件</div>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import axios from 'axios'

const pool = ref({})
const tickets = ref([])
const servers = ref([])
const replayEvents = ref([])
const metrics = ref({})
const queue = ref([])
const routing = ref([])
let timer = null

const sim = ref({ count: 5, rankBucket: 13, device: 'pc', region: 'cn-east' })

const replayList = computed(() => replayEvents.value.slice(-20))

function shardLabel(key) {
  const parts = key.split(':')
  return parts.length >= 4 ? `${parts[1]} · ${parts[2]} · bucket ${parts[3]}` : key
}
function nodeType(node) {
  const m = { 'node-a': 'primary', 'node-b': 'success', 'node-c': 'warning', 'node-d': 'danger' }
  return m[node] || 'info'
}
function loadPercent(s) {
  if (!s.capacity) return 0
  return Math.round((s.load / s.capacity) * 100)
}
function roleLabel(r) {
  return { TANK: '坦克', DPS: '输出', SUPPORT: '辅助', FLEX: '自由' }[r] || r || '—'
}
function deviceLabel(d) {
  return { PC: '键鼠', CONSOLE: '手柄', MOBILE: '触屏' }[d] || d || '—'
}
function riskLabel(r) {
  return { NORMAL: '正常', WATCH: '观察', HIGH: '高风险', BLACK: '黑名单' }[r] || r || '正常'
}
function riskType(r) {
  return { NORMAL: 'success', WATCH: 'warning', HIGH: 'danger', BLACK: 'danger' }[r] || 'info'
}
function fmtWait(ms) {
  if (ms == null) return '—'
  if (ms < 1000) return ms + 'ms'
  return (ms / 1000).toFixed(1) + 's'
}
function fmtTime(ts) {
  if (!ts) return '—'
  const d = new Date(ts)
  return d.toLocaleTimeString('zh-CN', { hour12: false })
}
function replayClass(evt) {
  const log = (evt.decisionLog || '').toString()
  if (log.includes('跨区') || log.includes('放宽')) return 'warn'
  if (log.includes('候选数')) return 'ok'
  return 'info'
}

async function refresh() {
  try {
    const [p, t, s, r, m, q, rt] = await Promise.all([
      axios.get('/api/v1/match/pool'),
      axios.get('/api/v1/match/tickets'),
      axios.get('/api/v1/servers'),
      axios.get('/api/v1/replay/events'),
      axios.get('/api/v1/match/metrics'),
      axios.get('/api/v1/match/queue'),
      axios.get('/api/v1/match/shard-routing')
    ])
    pool.value = p.data
    tickets.value = t.data
    servers.value = s.data
    replayEvents.value = r.data
    metrics.value = m.data
    queue.value = q.data
    routing.value = rt.data
  } catch (e) {
    console.error('刷新失败', e)
  }
}

async function tick() {
  await axios.post('/api/v1/match/tick')
  await refresh()
}

async function inject() {
  await axios.post('/api/v1/match/inject', sim.value)
  await refresh()
}

onMounted(() => {
  refresh()
  timer = setInterval(refresh, 3000)
})
onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.mm-app { min-height: 100vh; background: #f5f6f8; }
.topbar {
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 24px; height: 60px; background: #1f2733; color: #fff;
}
.topbar-right { display: flex; align-items: center; gap: 10px; }
.brand { display: flex; align-items: center; gap: 10px; }
.brand-icon { font-size: 22px; color: #f0b429; }
.brand-name { font-size: 20px; font-weight: 600; }
.brand-sub { font-size: 12px; color: #9aa4b2; }

.intro-banner {
  margin: 16px 24px 0; padding: 16px 20px;
  background: linear-gradient(135deg, #2c3a4f 0%, #1f2733 100%);
  border-radius: 10px; color: #fff;
}
.intro-text { display: flex; flex-direction: column; gap: 6px; }
.intro-title { font-size: 16px; font-weight: 600; color: #f0b429; }
.intro-desc { font-size: 13px; color: #c0c7d0; line-height: 1.6; }
.intro-highlight { font-size: 13px; color: #7db8ff; }

.mm-main { padding: 16px 24px 24px; }
.stats-row { margin-bottom: 16px; }
.stat-card { border-radius: 12px; }
.stat { text-align: center; padding: 8px 0; }
.stat-value { font-size: 28px; font-weight: 600; color: #409eff; }
.stat-label { color: #909399; font-size: 13px; margin-top: 4px; }

.panel { border-radius: 12px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }

/* 玩家模拟器 */
.simulator { display: flex; flex-direction: column; gap: 8px; }
.sim-row { display: flex; align-items: center; justify-content: space-between; }
.sim-row label { font-size: 13px; color: #606266; }
.sim-hint { font-size: 12px; color: #909399; line-height: 1.6; }

/* 分片路由 */
.routing-list { max-height: 260px; overflow-y: auto; }
.routing-row { display: flex; align-items: center; gap: 10px; padding: 7px 0; }
.routing-key { flex: 1; font-size: 12px; color: #606266; }
.routing-arrow { color: #c0c4cc; }
.routing-count { width: 46px; text-align: right; font-size: 12px; color: #909399; }
.node-legend { display: flex; gap: 8px; margin-top: 12px; flex-wrap: wrap; }
.node-chip { font-size: 11px; padding: 2px 8px; border-radius: 4px; color: #fff; }
.node-chip.node-a { background: #409eff; }
.node-chip.node-b { background: #67c23a; }
.node-chip.node-c { background: #e6a23c; }
.node-chip.node-d { background: #f56c6c; }

/* 战斗服 */
.server-list { max-height: 230px; overflow-y: auto; }
.server-row { display: flex; align-items: center; gap: 12px; padding: 8px 0; }
.server-name { width: 60px; font-size: 13px; font-weight: 600; color: #303133; }
.server-region { width: 80px; font-size: 12px; color: #909399; }
.server-load { flex: 1; }
.util-bar { display: flex; justify-content: space-between; align-items: center; margin-top: 12px; padding-top: 10px; border-top: 1px solid #ebeef5; }
.util-label { font-size: 13px; color: #606266; }
.util-value { font-size: 16px; font-weight: 600; color: #409eff; }

/* 等待队列 */
.wait-text { color: #67c23a; font-weight: 600; }
.wait-text.mid { color: #e6a23c; }
.wait-text.long { color: #f56c6c; }

/* 回放时间轴 */
.replay-title { font-size: 14px; font-weight: 600; color: #303133; margin: 14px 0 10px; }
.replay-timeline { max-height: 140px; overflow-y: auto; padding-left: 8px; }
.replay-item { display: flex; gap: 12px; padding: 6px 0; border-bottom: 1px dashed #f0f0f0; }
.replay-dot { width: 10px; height: 10px; border-radius: 50%; margin-top: 5px; flex-shrink: 0; }
.replay-dot.ok { background: #67c23a; }
.replay-dot.warn { background: #e6a23c; }
.replay-dot.info { background: #409eff; }
.replay-content { flex: 1; min-width: 0; }
.replay-desc { font-size: 12px; color: #606266; line-height: 1.5; }
.replay-meta { font-size: 11px; color: #c0c4cc; margin-top: 2px; }

.empty { color: #c0c4cc; text-align: center; padding: 20px; font-size: 13px; }
</style>
