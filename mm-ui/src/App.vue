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
      <!-- 统计卡片 -->
      <el-row :gutter="16" class="stats-row">
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ poolTotal }}</div><div class="stat-label">匹配池玩家数</div></div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ tickets.length }}</div><div class="stat-label">已生成对局票</div></div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ activeServers }}</div><div class="stat-label">活跃战斗服</div></div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="hover" class="stat-card">
            <div class="stat"><div class="stat-value">{{ replayEvents.length }}</div><div class="stat-label">决策回放事件</div></div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <!-- 匹配池分片（动态可视化） -->
        <el-col :span="12">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header">
                <span>匹配池分片分布</span>
                <el-button size="small" @click="refresh">刷新</el-button>
              </div>
            </template>
            <div class="shard-list">
              <div v-for="item in poolList" :key="item.shardKey" class="shard-row">
                <div class="shard-key">{{ shardLabel(item.shardKey) }}</div>
                <div class="shard-bar">
                  <div class="shard-fill" :style="{ width: shardWidth(item.count) }"></div>
                </div>
                <div class="shard-count">{{ item.count }}</div>
              </div>
              <div v-if="!poolList.length" class="empty">暂无玩家入池</div>
            </div>
          </el-card>
        </el-col>

        <!-- 战斗服负载 -->
        <el-col :span="12">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="card-header">
                <span>战斗服实例（装箱调度）</span>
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
          </el-card>
        </el-col>
      </el-row>

      <!-- 对局票与回放时间轴 -->
      <el-card shadow="never" class="panel" style="margin-top: 16px">
        <template #header>
          <div class="card-header">
            <span>对局票与决策回放</span>
            <el-button size="small" type="success" @click="tick">手动触发一轮调度</el-button>
          </div>
        </template>
        <el-table :data="tickets" size="small" max-height="320">
          <el-table-column prop="ticketId" label="对局票 ID" width="240" />
          <el-table-column prop="mode" label="玩法" width="100" />
          <el-table-column label="人数" width="80">
            <template #default="{ row }">{{ row.groups?.[0]?.players?.length ?? 0 }}</template>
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

        <!-- 回放时间轴 -->
        <div class="replay-title">决策回放时间轴</div>
        <div class="replay-timeline">
          <div v-for="(evt, idx) in replayEvents.slice(-20)" :key="idx" class="replay-item">
            <div class="replay-dot" :class="replayClass(evt)"></div>
            <div class="replay-content">
              <div class="replay-desc">{{ evt.description || evt.event || JSON.stringify(evt) }}</div>
            </div>
          </div>
          <div v-if="!replayEvents.length" class="empty">暂无回放事件</div>
        </div>
      </el-card>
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
let timer = null

const poolTotal = computed(() => Object.values(pool.value).reduce((a, b) => a + b, 0))
const poolList = computed(() =>
  Object.entries(pool.value).map(([shardKey, count]) => ({ shardKey, count }))
)
const activeServers = computed(() => servers.value.filter(s => s.load > 0).length)

function shardLabel(key) {
  // game:mode:region:bucket -> region/bucket
  const parts = key.split(':')
  return parts.length >= 4 ? `${parts[1]} · ${parts[2]} · bucket ${parts[3]}` : key
}

function shardWidth(count) {
  const max = Math.max(1, ...poolList.value.map(i => i.count))
  return Math.max(4, Math.round((count / max) * 100)) + '%'
}

function loadPercent(s) {
  if (!s.capacity) return 0
  return Math.round((s.load / s.capacity) * 100)
}

function replayClass(evt) {
  const t = (evt.type || evt.event || '').toString()
  if (t.includes('match') || t.includes('success') || t.includes('完成')) return 'ok'
  if (t.includes('fail') || t.includes('error')) return 'err'
  return 'info'
}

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
.mm-app { min-height: 100vh; background: #f5f6f8; }
.topbar {
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 24px; height: 60px; background: #1f2733; color: #fff;
}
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

.shard-list { max-height: 300px; overflow-y: auto; }
.shard-row { display: flex; align-items: center; gap: 12px; padding: 8px 0; }
.shard-key { width: 180px; font-size: 12px; color: #606266; flex-shrink: 0; }
.shard-bar { flex: 1; height: 16px; background: #eef1f5; border-radius: 8px; overflow: hidden; }
.shard-fill { height: 100%; background: linear-gradient(90deg, #409eff, #67c23a); border-radius: 8px; transition: width 0.5s; }
.shard-count { width: 40px; text-align: right; font-size: 13px; font-weight: 600; color: #303133; }

.server-list { max-height: 300px; overflow-y: auto; }
.server-row { display: flex; align-items: center; gap: 12px; padding: 8px 0; }
.server-name { width: 100px; font-size: 13px; font-weight: 600; color: #303133; }
.server-region { width: 90px; font-size: 12px; color: #909399; }
.server-load { flex: 1; }

.replay-title { font-size: 14px; font-weight: 600; color: #303133; margin: 20px 0 12px; }
.replay-timeline { max-height: 200px; overflow-y: auto; padding-left: 8px; }
.replay-item { display: flex; gap: 12px; padding: 6px 0; }
.replay-dot { width: 10px; height: 10px; border-radius: 50%; margin-top: 5px; flex-shrink: 0; }
.replay-dot.ok { background: #67c23a; }
.replay-dot.err { background: #f56c6c; }
.replay-dot.info { background: #409eff; }
.replay-content { flex: 1; }
.replay-desc { font-size: 12px; color: #606266; line-height: 1.5; }

.empty { color: #c0c4cc; text-align: center; padding: 20px; font-size: 13px; }
</style>
