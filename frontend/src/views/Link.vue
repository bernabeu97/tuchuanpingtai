<template>
  <div>
    <div class="page-head">
      <div>
        <h1>链路保障</h1>
        <p>断链自动重连、边缘缓存、断点续传与心跳检测，保障弱网与抖动环境下视频连续可用</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="reconnectAll"><el-icon><Refresh /></el-icon>一键重连离线点位</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">平均链路质量分</div><div class="value">{{ fmt(summary.avg_score, 1) }}<small>分</small></div><div class="hint">满分 100 · 综合评分</div><div class="bar" :style="{ background: scoreColor(summary.avg_score) }"></div></div>
      <div class="kpi-card"><div class="label">平均时延</div><div class="value">{{ fmt(summary.avg_latency, 0) }}<small>ms</small></div><div class="hint">抖动 {{ fmt(summary.avg_jitter, 1) }} ms</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">平均丢包率</div><div class="value">{{ fmt(summary.avg_loss, 2) }}<small>%</small></div><div class="hint">弱网阈值 3%</div><div class="bar" style="background:#f59e0b"></div></div>
      <div class="kpi-card"><div class="label">累计重连次数</div><div class="value">{{ summary.reconnects || 0 }}<small>次</small></div><div class="hint">待续传分片 {{ summary.resend || 0 }}</div><div class="bar" style="background:#dc2626"></div></div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">链路质量趋势（近 24 个采样点）</span><span class="card-sub">质量分 / 时延 / 丢包</span></div>
        <div ref="trendRef" style="height:220px"></div>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">链路质量分布</span><span class="card-sub">按最新采样点</span></div>
        <div ref="distRef" style="height:220px"></div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">边缘缓存与断点续传</span><span class="card-sub">断链期间本地缓存，恢复后按分片续传</span></div>
      <el-table :data="edgeCache" size="small">
        <el-table-column prop="device_name" label="点位名称" min-width="150" />
        <el-table-column label="边缘缓存" width="180">
          <template #default="{ row }">
            <el-progress :percentage="Math.min(100, Math.round((row.edge_cache_mb || 0) / 5))" :stroke-width="8" :show-text="false" color="#2563eb" />
          </template>
        </el-table-column>
        <el-table-column label="缓存大小" width="110"><template #default="{ row }">{{ row.edge_cache_mb }} MB</template></el-table-column>
        <el-table-column prop="resend_pending" label="待续传分片" width="110" />
        <el-table-column prop="reconnect_count" label="重连次数" width="100" />
        <el-table-column label="续传状态" width="110">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.resend_pending > 0 ? 'orange' : 'green'"><span class="dot"></span>{{ row.resend_pending > 0 ? '续传中' : '正常' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="card-head">
        <span class="card-title">点位链路状态</span>
        <span class="card-sub">按质量分升序，优先关注弱链路点位</span>
      </div>
      <el-table :data="items" size="small" v-loading="loading">
        <el-table-column prop="device_code" label="编码" width="96" />
        <el-table-column prop="device_name" label="点位名称" min-width="140" />
        <el-table-column prop="protocol" label="协议" width="96" />
        <el-table-column label="设备状态" width="96">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.device_status === 'ONLINE' ? 'green' : (row.device_status === 'ALARM' ? 'orange' : 'red')"><span class="dot"></span>{{ statusText(row.device_status) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="质量分" width="130">
          <template #default="{ row }">
            <el-progress :percentage="row.quality_score" :stroke-width="7" :color="scoreColor(row.quality_score)" :format="(p) => p + ' 分'" />
          </template>
        </el-table-column>
        <el-table-column label="丢包率" width="86"><template #default="{ row }">{{ row.packet_loss }}%</template></el-table-column>
        <el-table-column label="时延" width="86"><template #default="{ row }">{{ row.latency_ms }} ms</template></el-table-column>
        <el-table-column label="抖动" width="82"><template #default="{ row }">{{ row.jitter_ms }} ms</template></el-table-column>
        <el-table-column prop="reconnect_count" label="重连" width="72" />
        <el-table-column label="链路判定" width="100">
          <template #default="{ row }">
            <span class="pill-tag" :class="levelClass(row.quality_score)">{{ levelText(row.quality_score) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="openDetail(row)">趋势</span>
            <span class="link-btn" @click="reconnect(row)">重连</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-drawer v-model="drawer" :title="`链路趋势 · ${current?.device_name || ''}`" size="560px">
      <div class="kv" v-if="current">
        <span class="k">点位编码</span><span class="v mono">{{ current.device_code }}</span>
        <span class="k">接入协议</span><span class="v">{{ current.protocol }}</span>
        <span class="k">质量分</span><span class="v">{{ current.quality_score }} 分（{{ levelText(current.quality_score) }}）</span>
        <span class="k">丢包 / 时延</span><span class="v">{{ current.packet_loss }}% / {{ current.latency_ms }} ms</span>
        <span class="k">重连 / 续传</span><span class="v">{{ current.reconnect_count }} 次 / 待续传 {{ current.resend_pending }} 分片</span>
      </div>
      <div ref="drawerRef" style="height:240px;margin-top:16px"></div>
      <div style="margin-top:16px">
        <div class="card-title" style="margin-bottom:8px">历史采样（近 48 次）</div>
        <el-table :data="history" size="small" max-height="260">
          <el-table-column prop="sampled_at" label="采样时间" width="160" />
          <el-table-column prop="quality_score" label="质量分" width="80" />
          <el-table-column prop="latency_ms" label="时延(ms)" width="90" />
          <el-table-column prop="packet_loss" label="丢包(%)" width="86" />
          <el-table-column prop="jitter_ms" label="抖动(ms)" />
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const loading = ref(false)
const summary = ref({})
const items = ref([])
const edgeCache = ref([])
const trendRef = ref(null)
const distRef = ref(null)
const drawerRef = ref(null)
const drawer = ref(false)
const current = ref(null)
const history = ref([])
let trendChart = null, distChart = null, drawerChart = null

const fmt = (v, n) => (v === null || v === undefined ? '-' : Number(v).toFixed(n))
const statusText = (s) => ({ ONLINE: '在线', OFFLINE: '离线', ALARM: '告警' }[s] || s)
const scoreColor = (s) => (s >= 90 ? '#10b981' : (s >= 75 ? '#2563eb' : (s >= 60 ? '#f59e0b' : '#dc2626')))
const levelText = (s) => (s >= 90 ? '优' : (s >= 75 ? '良' : (s >= 60 ? '中' : '差')))
const levelClass = (s) => (s >= 90 ? 'green' : (s >= 75 ? 'blue' : (s >= 60 ? 'orange' : 'red')))

async function load() {
  loading.value = true
  try {
    const [ov, st] = await Promise.all([api.linkOverview(), api.linkStats()])
    summary.value = ov.summary || {}
    items.value = ov.items || []
    edgeCache.value = st.edgeCache || []
    await nextTick()
    renderTrend((st.trend || []).slice().reverse())
    renderDist(st.distribution || [])
  } finally { loading.value = false }
}

function renderTrend(trend) {
  if (!trendRef.value) return
  if (!trendChart) trendChart = echarts.init(trendRef.value)
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['质量分', '时延(ms)', '丢包率(%)'], top: 0, textStyle: { fontSize: 11, color: '#64748b' } },
    grid: { left: 44, right: 44, top: 34, bottom: 26 },
    xAxis: { type: 'category', data: trend.map((t) => t.t), axisLabel: { color: '#94a3b8', fontSize: 10 }, axisLine: { lineStyle: { color: '#e2e8f0' } } },
    yAxis: [
      { type: 'value', name: '分', max: 100, axisLabel: { color: '#94a3b8', fontSize: 10 }, splitLine: { lineStyle: { color: '#f1f5f9' } } },
      { type: 'value', name: 'ms/%', axisLabel: { color: '#94a3b8', fontSize: 10 }, splitLine: { show: false } }
    ],
    series: [
      { name: '质量分', type: 'line', smooth: true, symbol: 'none', data: trend.map((t) => Number(t.score || 0).toFixed(1)), lineStyle: { color: '#10b981', width: 2 }, areaStyle: { color: 'rgba(16,185,129,.08)' } },
      { name: '时延(ms)', type: 'line', smooth: true, symbol: 'none', yAxisIndex: 1, data: trend.map((t) => Math.round(t.latency || 0)), lineStyle: { color: '#2563eb', width: 1.5 } },
      { name: '丢包率(%)', type: 'line', smooth: true, symbol: 'none', yAxisIndex: 1, data: trend.map((t) => Number(t.loss || 0).toFixed(1)), lineStyle: { color: '#f59e0b', width: 1.5 } }
    ]
  })
}

function renderDist(dist) {
  if (!distRef.value) return
  if (!distChart) distChart = echarts.init(distRef.value)
  const colors = { 优: '#10b981', 良: '#2563eb', 中: '#f59e0b', 差: '#dc2626' }
  distChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { fontSize: 11, color: '#64748b' } },
    series: [{
      type: 'pie', radius: ['46%', '70%'], center: ['50%', '44%'],
      label: { formatter: '{b}\n{c} 台', fontSize: 11, color: '#475569' },
      data: dist.map((d) => ({ name: d.level, value: d.count, itemStyle: { color: colors[d.level] || '#94a3b8' } }))
    }]
  })
}

async function reconnect(row) {
  await api.linkReconnect(row.device_id)
  ElMessage.success(`已对「${row.device_name}」下发断链重连指令`)
  load()
}
async function reconnectAll() {
  const offline = items.value.filter((i) => i.device_status === 'OFFLINE')
  if (!offline.length) return ElMessage.info('当前无离线点位')
  for (const r of offline) await api.linkReconnect(r.device_id)
  ElMessage.success(`已对 ${offline.length} 个离线点位下发重连指令`)
  load()
}
async function openDetail(row) {
  current.value = row
  history.value = await api.linkDevice(row.device_id)
  drawer.value = true
  await nextTick()
  if (!drawerRef.value) return
  if (!drawerChart) drawerChart = echarts.init(drawerRef.value)
  const h = history.value.slice().reverse()
  drawerChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['质量分', '时延(ms)'], top: 0, textStyle: { fontSize: 11, color: '#64748b' } },
    grid: { left: 44, right: 44, top: 34, bottom: 26 },
    xAxis: { type: 'category', data: h.map((x) => String(x.sampled_at || '').slice(11, 16)), axisLabel: { color: '#94a3b8', fontSize: 10 } },
    yAxis: [
      { type: 'value', max: 100, axisLabel: { color: '#94a3b8', fontSize: 10 }, splitLine: { lineStyle: { color: '#f1f5f9' } } },
      { type: 'value', axisLabel: { color: '#94a3b8', fontSize: 10 }, splitLine: { show: false } }
    ],
    series: [
      { name: '质量分', type: 'line', smooth: true, symbol: 'none', data: h.map((x) => x.quality_score), lineStyle: { color: '#2563eb', width: 2 } },
      { name: '时延(ms)', type: 'line', smooth: true, symbol: 'none', yAxisIndex: 1, data: h.map((x) => x.latency_ms), lineStyle: { color: '#f59e0b', width: 1.5 } }
    ]
  })
}

onMounted(load)
</script>
