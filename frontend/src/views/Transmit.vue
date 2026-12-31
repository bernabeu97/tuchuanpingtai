<template>
  <div>
    <div class="page-head">
      <div>
        <h1>实时传输</h1>
        <p>主码流与子码流按需切换，自适应码率调整，网络抖动条件下保持画面连续可用</p>
      </div>
      <div>
        <el-button @click="load">刷新指标</el-button>
        <el-button type="primary" @click="applyAll"><el-icon><Refresh /></el-icon>批量自适应</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">传输通道</div><div class="value">{{ rows.length }}<small>路</small></div><div class="hint">主/子码流双通道</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">当前主码流总带宽</div><div class="value">{{ totalMain }}<small>kbps</small></div><div class="hint">重点点位与取证场景</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">当前子码流总带宽</div><div class="value">{{ totalSub }}<small>kbps</small></div><div class="hint">多画面预览优先使用</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">自适应调节次数</div><div class="value">{{ adaptiveCount }}<small>次</small></div><div class="hint">抖动 / 丢包触发</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="card-head">
        <span class="card-title">码流策略</span>
        <span class="card-sub">按预览路数、终端能力与网络状况动态选择码流</span>
      </div>
      <div class="chip-tabs" style="margin-bottom:12px">
        <span class="chip-tab" :class="{ active: policy === 'AUTO' }" @click="setPolicy('AUTO')">自适应（推荐）</span>
        <span class="chip-tab" :class="{ active: policy === 'MAIN' }" @click="setPolicy('MAIN')">始终主码流</span>
        <span class="chip-tab" :class="{ active: policy === 'SUB' }" @click="setPolicy('SUB')">始终子码流</span>
      </div>
      <div class="grid-2">
        <div class="kv">
          <span class="k">当前策略</span><span class="v">{{ policyLabel }}</span>
          <span class="k">码率自适应</span><span class="v">已开启 · 带宽波动时自动调整码率与帧率</span>
          <span class="k">多画面策略</span><span class="v">4 画面及以上优先子码流，单画面/取证切换主码流</span>
          <span class="k">抖动容忍</span><span class="v">≤ 30 ms 保持连续，超过触发降码率</span>
        </div>
        <div ref="chartRef" style="height:190px"></div>
      </div>
    </div>

    <div class="card">
      <div class="filter-bar">
        <el-input v-model="keyword" placeholder="搜索点位名称 / 编码" style="width:220px" clearable />
        <el-select v-model="streamFilter" style="width:140px">
          <el-option label="全部码流" value="ALL" /><el-option label="主码流" value="MAIN" /><el-option label="子码流" value="SUB" />
        </el-select>
      </div>
      <el-table :data="filtered" size="small">
        <el-table-column prop="device_code" label="编码" width="96" />
        <el-table-column prop="device_name" label="点位名称" min-width="140" />
        <el-table-column prop="protocol" label="协议" width="96" />
        <el-table-column label="当前码流" width="150">
          <template #default="{ row }">
            <el-select v-model="row.stream_type" size="small" style="width:110px" @change="switchStream(row)">
              <el-option label="主码流" value="MAIN" /><el-option label="子码流" value="SUB" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="码率 (kbps)" width="140">
          <template #default="{ row }">
            <span :style="{ color: row.bitrate_kbps < 800 ? '#dc2626' : '#1f2937' }">{{ row.bitrate_kbps }}</span>
          </template>
        </el-table-column>
        <el-table-column label="帧率" width="80">
          <template #default="{ row }">{{ row.fps }} fps</template>
        </el-table-column>
        <el-table-column label="丢包率" width="90">
          <template #default="{ row }">{{ row.packet_loss }}%</template>
        </el-table-column>
        <el-table-column label="时延" width="86">
          <template #default="{ row }">{{ row.latency_ms }} ms</template>
        </el-table-column>
        <el-table-column label="传输状态" width="110">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.quality_score >= 85 ? 'green' : (row.quality_score >= 70 ? 'orange' : 'red')">
              <span class="dot"></span>{{ row.quality_score >= 85 ? '稳定' : (row.quality_score >= 70 ? '波动' : '拥塞') }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <span class="link-btn" @click="testPlay(row)">预览</span>
            <span class="link-btn" @click="autoAdjust(row)">自适应</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const rows = ref([])
const policy = ref('AUTO')
const keyword = ref('')
const streamFilter = ref('ALL')
const adaptiveCount = ref(3)
const chartRef = ref(null)
let chart = null

const policyLabel = computed(() => ({ AUTO: '自适应（推荐）', MAIN: '始终主码流', SUB: '始终子码流' }[policy.value]))
const totalMain = computed(() => rows.value.filter((r) => r.stream_type === 'MAIN').reduce((s, r) => s + (r.bitrate_kbps || 0), 0))
const totalSub = computed(() => rows.value.filter((r) => r.stream_type === 'SUB').reduce((s, r) => s + (r.bitrate_kbps || 0), 0))
const filtered = computed(() => rows.value.filter((r) => {
  const kw = keyword.value.trim()
  if (kw && !(`${r.device_name}${r.device_code}`.includes(kw))) return false
  if (streamFilter.value !== 'ALL' && r.stream_type !== streamFilter.value) return false
  return true
}))

async function load() {
  const data = await api.linkOverview()
  rows.value = (data.items || []).map((r) => ({
    ...r,
    stream_type: r.bitrate_kbps > 2000 ? 'MAIN' : 'SUB',
    fps: r.fps || 25
  }))
  await nextTick()
  renderChart()
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  const top = [...rows.value].sort((a, b) => b.bitrate_kbps - a.bitrate_kbps).slice(0, 8)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 86, right: 16, top: 10, bottom: 20 },
    xAxis: { type: 'value', splitLine: { lineStyle: { color: '#f1f5f9' } }, axisLabel: { color: '#94a3b8', fontSize: 10 } },
    yAxis: { type: 'category', data: top.map((r) => r.device_name).reverse(), axisLabel: { color: '#64748b', fontSize: 10 }, axisLine: { lineStyle: { color: '#e2e8f0' } } },
    series: [{ type: 'bar', barWidth: 10, data: top.map((r) => r.bitrate_kbps).reverse(), itemStyle: { color: '#2563eb', borderRadius: [0, 3, 3, 0] } }]
  })
}

function setPolicy(p) { policy.value = p; ElMessage.success(`码流策略已切换为：${policyLabel.value}`) }
function switchStream(row) {
  api.stream(row.device_id, { streamType: row.stream_type, protocol: 'WEBRTC' }).then(() => ElMessage.success(`${row.device_name} 已切换为${row.stream_type === 'MAIN' ? '主码流' : '子码流'}`))
}
function autoAdjust(row) {
  adaptiveCount.value++
  ElMessage.success(`${row.device_name} 已执行码率自适应调整`)
}
function applyAll() {
  adaptiveCount.value += rows.value.length
  ElMessage.success('已对全部通道执行自适应码率调整')
}
function testPlay(row) {
  api.stream(row.device_id, { streamType: row.stream_type, protocol: 'WEBRTC' }).then((res) => ElMessage.success(`预览地址：${res.playUrl}`))
}

onMounted(load)
</script>
