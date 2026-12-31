<template>
  <div>
    <div class="page-head">
      <div>
        <h1>工作台首页</h1>
        <p>统一接入 · 可靠传输 · 智能处理 · 安全可控</p>
      </div>
      <div>
        <el-button type="primary" @click="$router.push('/preview')"><el-icon><VideoCamera /></el-icon>实时预览</el-button>
        <el-button @click="$router.push('/device/access')">视频接入</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="label">接入点位总数</div>
        <div class="value">{{ ov.totalDevices }}<small>台</small></div>
        <div class="hint">在线 {{ ov.onlineDevices }} 台 · 在线率 {{ ov.onlineRate }}%</div>
        <div class="bar"></div>
      </div>
      <div class="kpi-card">
        <div class="label">今日告警</div>
        <div class="value">{{ ov.todayAlerts }}<small>条</small></div>
        <div class="hint">待处置 {{ ov.pendingAlerts }} 条</div>
        <div class="bar" style="background:#f59e0b"></div>
      </div>
      <div class="kpi-card">
        <div class="label">录像文件</div>
        <div class="value">{{ ov.totalRecordings }}<small>个</small></div>
        <div class="hint">存储已用 {{ ov.storageUsedTb }} TB / {{ ov.storageTotalTb }} TB</div>
        <div class="bar" style="background:#10b981"></div>
      </div>
      <div class="kpi-card">
        <div class="label">待处理审批</div>
        <div class="value">{{ ov.pendingApprovals }}<small>条</small></div>
        <div class="hint">导出审批 · 敏感操作留痕</div>
        <div class="bar" style="background:#8b5cf6"></div>
      </div>
    </div>

    <div class="grid-2-1">
      <div class="card">
        <div class="card-head">
          <span class="card-title">近 7 日告警趋势</span>
          <span class="card-sub">来源：智能告警事件</span>
        </div>
        <div ref="trendRef" style="height:240px"></div>
      </div>
      <div class="card">
        <div class="card-head">
          <span class="card-title">告警类型分布</span>
          <span class="card-sub">按类型统计</span>
        </div>
        <div ref="typeRef" style="height:240px"></div>
      </div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head">
          <span class="card-title">实时码流带宽</span>
          <span class="card-sub">主码流 / 子码流 (kbps)</span>
        </div>
        <div ref="bwRef" style="height:230px"></div>
      </div>
      <div class="card">
        <div class="card-head">
          <span class="card-title">点位运行状态</span>
          <span class="card-sub">按分组查看</span>
        </div>
        <div style="max-height:230px;overflow:auto">
          <el-table :data="deviceStatus" size="small" :show-header="true">
            <el-table-column prop="name" label="点位" min-width="130" />
            <el-table-column prop="protocol" label="协议" width="80" />
            <el-table-column label="状态" width="86">
              <template #default="{ row }">
                <span class="pill-tag" :class="row.status === 'ONLINE' ? 'green' : (row.status === 'ALARM' ? 'orange' : 'red')">
                  <span class="dot"></span>{{ statusText(row.status) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="online_rate" label="在线率" width="76">
              <template #default="{ row }">{{ row.online_rate }}%</template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head">
          <span class="card-title">待办事项</span>
          <span class="card-sub">需及时处理</span>
        </div>
        <div class="stat-list">
          <div class="stat-row" v-for="t in todos" :key="t.name">
            <span class="name">{{ t.name }}</span>
            <span class="pill-tag" :class="t.count > 0 ? 'orange' : 'green'">{{ t.count }} 条</span>
            <span class="link-btn" @click="$router.push(t.path)">去处理</span>
          </div>
        </div>
      </div>
      <div class="card">
        <div class="card-head">
          <span class="card-title">快捷入口</span>
          <span class="card-sub">常用功能</span>
        </div>
        <div class="quick-grid">
          <div class="quick-item" v-for="q in quicks" :key="q.name" @click="$router.push(q.path)">
            <el-icon class="q-ico"><component :is="q.icon" /></el-icon>
            <div class="q-name">{{ q.name }}</div>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <span class="card-title">最近操作</span>
        <span class="card-sub">审计日志</span>
      </div>
      <el-table :data="recentAudit" size="small">
        <el-table-column prop="created_at" label="时间" width="170" />
        <el-table-column prop="username" label="操作人" width="110" />
        <el-table-column prop="module" label="模块" width="120" />
        <el-table-column prop="action" label="操作" width="130" />
        <el-table-column prop="target" label="对象" min-width="160" />
        <el-table-column prop="detail" label="详情" min-width="200" show-overflow-tooltip />
        <el-table-column label="结果" width="80">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.result === 'SUCCESS' ? 'green' : 'red'">{{ row.result === 'SUCCESS' ? '成功' : '失败' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { api } from '../api'

const ov = ref({})
const deviceStatus = ref([])
const recentAudit = ref([])
const trendRef = ref(null)
const typeRef = ref(null)
const bwRef = ref(null)

const statusText = (s) => ({ ONLINE: '在线', OFFLINE: '离线', ALARM: '告警' }[s] || s)
const todos = ref([
  { name: '待处置告警事件', count: 0, path: '/alert' },
  { name: '待审批导出申请', count: 0, path: '/security' },
  { name: '离线设备待排查', count: 0, path: '/device/access' },
  { name: '弱链路待优化', count: 0, path: '/device/link' },
  { name: '离线/异常服务', count: 0, path: '/ops' }
])
const quicks = [
  { name: '实时预览', path: '/preview', icon: 'VideoCamera' },
  { name: '录像检索', path: '/record', icon: 'Film' },
  { name: '智能告警', path: '/alert', icon: 'Bell' },
  { name: '图像增强', path: '/enhance', icon: 'MagicStick' },
  { name: '视频接入', path: '/device/access', icon: 'Connection' },
  { name: '链路保障', path: '/device/link', icon: 'Odometer' },
  { name: '系统运维', path: '/ops', icon: 'Monitor' },
  { name: '用户权限', path: '/user', icon: 'User' }
]

function initCharts(trend, types, bw) {
  const t = echarts.init(trendRef.value)
  t.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['新增告警', '已处置'], right: 0, top: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11, color: '#64748b' } },
    grid: { left: 36, right: 10, top: 34, bottom: 24 },
    xAxis: { type: 'category', data: trend.days, axisLine: { lineStyle: { color: '#e2e8f0' } }, axisLabel: { color: '#94a3b8', fontSize: 11 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f1f5f9' } }, axisLabel: { color: '#94a3b8', fontSize: 11 } },
    series: [
      { name: '新增告警', type: 'bar', barWidth: 12, itemStyle: { color: '#2563eb', borderRadius: [3, 3, 0, 0] }, data: trend.counts },
      { name: '已处置', type: 'bar', barWidth: 12, itemStyle: { color: '#93c5fd', borderRadius: [3, 3, 0, 0] }, data: trend.handled }
    ]
  })
  const ty = echarts.init(typeRef.value)
  ty.setOption({
    tooltip: { trigger: 'item' },
    legend: { orient: 'vertical', right: 0, top: 'middle', itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11, color: '#64748b' } },
    series: [{
      type: 'pie', radius: ['48%', '72%'], center: ['36%', '50%'],
      label: { show: false },
      data: (types || []).map((x) => ({ name: x.name, value: x.value })),
      itemStyle: { borderColor: '#fff', borderWidth: 2 }
    }],
    color: ['#2563eb', '#10b981', '#f59e0b', '#8b5cf6', '#ef4444', '#06b6d4', '#64748b', '#ec4899']
  })
  const b = echarts.init(bwRef.value)
  b.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['主码流', '子码流'], right: 0, top: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11, color: '#64748b' } },
    grid: { left: 48, right: 10, top: 34, bottom: 24 },
    xAxis: { type: 'category', data: bw.hours, axisLine: { lineStyle: { color: '#e2e8f0' } }, axisLabel: { color: '#94a3b8', fontSize: 11 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f1f5f9' } }, axisLabel: { color: '#94a3b8', fontSize: 11 } },
    series: [
      { name: '主码流', type: 'bar', stack: 'bw', barWidth: 14, itemStyle: { color: '#2563eb' }, data: bw.main },
      { name: '子码流', type: 'bar', stack: 'bw', barWidth: 14, itemStyle: { color: '#93c5fd', borderRadius: [3, 3, 0, 0] }, data: bw.sub }
    ]
  })
  window.addEventListener('resize', () => { t.resize(); ty.resize(); b.resize() })
}

onMounted(async () => {
  const [o, ds, q] = await Promise.all([api.dashboardOverview(), api.dashboardDeviceStatus(), api.dashboardQuick()])
  ov.value = o
  deviceStatus.value = ds
  recentAudit.value = q.recentAudit || []
  todos.value[0].count = o.pendingAlerts
  todos.value[1].count = o.pendingApprovals
  todos.value[2].count = (ds || []).filter((d) => d.status === 'OFFLINE').length
  todos.value[4].count = (q.services || []).filter((s) => s.status !== 'UP').length
  const [trend, types, bw, linkOv] = await Promise.all([api.dashboardAlertTrend(), api.dashboardAlertTypes(), api.dashboardBandwidth(), api.linkOverview()])
  todos.value[3].count = (linkOv.items || []).filter((i) => i.quality_score < 75).length
  await nextTick()
  initCharts(trend, types, bw)
})
</script>
