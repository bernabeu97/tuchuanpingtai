<template>
  <div>
    <div class="page-head">
      <div>
        <h1>智能告警</h1>
        <p>区域入侵、越界、人车检测、遮挡、画面异常、设备离线、烟火等智能告警，支持确认处置与平台推送</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button @click="ruleDialog = true"><el-icon><Setting /></el-icon>告警规则</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">待处置告警</div><div class="value" style="color:#dc2626">{{ stats.pending || 0 }}<small>条</small></div><div class="hint">需确认处置</div><div class="bar" style="background:#dc2626"></div></div>
      <div class="kpi-card"><div class="label">处置中</div><div class="value" style="color:#d97706">{{ stats.handling || 0 }}<small>条</small></div><div class="hint">已确认，处理中</div><div class="bar" style="background:#f59e0b"></div></div>
      <div class="kpi-card"><div class="label">已处置</div><div class="value" style="color:#059669">{{ stats.handled || 0 }}<small>条</small></div><div class="hint">已核实并处置</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">今日新增</div><div class="value">{{ stats.today || 0 }}<small>条</small></div><div class="hint">24 小时内告警</div><div class="bar" style="background:#2563eb"></div></div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">告警类型分布</span><span class="card-sub">全部告警事件</span></div>
        <div ref="typeRef" style="height:210px"></div>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">近 7 日告警趋势</span><span class="card-sub">按日统计</span></div>
        <div ref="dayRef" style="height:210px"></div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">告警事件</span><span class="card-sub">点击「详情」查看处置记录</span></div>
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="告警编号 / 标题 / 描述" style="width:210px" clearable @keyup.enter="loadEvents" />
        <el-select v-model="query.status" style="width:120px" @change="loadEvents">
          <el-option label="全部状态" value="ALL" /><el-option label="待处置" value="PENDING" /><el-option label="处置中" value="HANDLING" />
          <el-option label="已处置" value="HANDLED" /><el-option label="已关闭" value="CLOSED" />
        </el-select>
        <el-select v-model="query.alertType" style="width:130px" @change="loadEvents">
          <el-option label="全部类型" value="ALL" /><el-option v-for="(v, k) in typeMap" :key="k" :label="v" :value="k" />
        </el-select>
        <el-select v-model="query.level" style="width:110px" @change="loadEvents">
          <el-option label="全部级别" value="ALL" /><el-option label="高" value="HIGH" /><el-option label="中" value="MEDIUM" /><el-option label="低" value="LOW" />
        </el-select>
        <el-select v-model="query.deviceId" placeholder="全部点位" clearable style="width:170px" @change="loadEvents">
          <el-option v-for="d in devices" :key="d.id" :label="d.name" :value="d.id" />
        </el-select>
        <el-button type="primary" @click="loadEvents">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" size="small" v-loading="loading">
        <el-table-column prop="alert_no" label="告警编号" width="140">
          <template #default="{ row }"><span class="mono">{{ row.alert_no }}</span></template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }"><span class="pill-tag orange">{{ typeMap[row.alert_type] || row.alert_type }}</span></template>
        </el-table-column>
        <el-table-column label="级别" width="70">
          <template #default="{ row }"><span class="pill-tag" :class="levelClass(row.level)">{{ levelText(row.level) }}</span></template>
        </el-table-column>
        <el-table-column prop="title" label="告警标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="device_name" label="关联点位" width="130" />
        <el-table-column prop="occurred_at" label="发生时间" width="150" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <span class="pill-tag" :class="statusClass(row.status)"><span class="dot"></span>{{ statusText(row.status) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="openDetail(row)">详情</span>
            <span class="link-btn" v-if="row.status === 'PENDING'" @click="dispose(row, 'CONFIRM')">确认</span>
            <span class="link-btn" v-if="row.status !== 'CLOSED'" @click="dispose(row, 'HANDLE')">处置</span>
            <span class="link-btn" v-if="!row.pushed" @click="push(row)">推送</span>
          </template>
        </el-table-column>
      </el-table>
      <div style="display:flex;justify-content:flex-end;margin-top:12px">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="query.size" :current-page="query.page" @current-change="(p) => { query.page = p; loadEvents() }" />
      </div>
    </div>

    <el-drawer v-model="detailDrawer" :title="`告警详情 · ${detail?.alert_no || ''}`" size="540px">
      <div v-if="detail" class="kv">
        <span class="k">告警编号</span><span class="v mono">{{ detail.alert_no }}</span>
        <span class="k">告警类型</span><span class="v">{{ typeMap[detail.alert_type] || detail.alert_type }}</span>
        <span class="k">告警级别</span><span class="v">{{ levelText(detail.level) }}</span>
        <span class="k">告警标题</span><span class="v">{{ detail.title }}</span>
        <span class="k">告警描述</span><span class="v">{{ detail.description }}</span>
        <span class="k">关联点位</span><span class="v">{{ detail.device_name }}（{{ detail.device_code }}）</span>
        <span class="k">发生时间</span><span class="v">{{ detail.occurred_at }}</span>
        <span class="k">状态</span><span class="v">{{ statusText(detail.status) }}</span>
        <span class="k">处置人</span><span class="v">{{ detail.handler || '-' }}</span>
        <span class="k">处置时间</span><span class="v">{{ detail.handled_at || '-' }}</span>
        <span class="k">处置说明</span><span class="v">{{ detail.handle_remark || '-' }}</span>
        <span class="k">取证截图</span><span class="v mono">{{ detail.snapshot_path }}</span>
      </div>
      <div style="margin-top:16px">
        <div class="card-title" style="margin-bottom:8px">处置记录</div>
        <el-table :data="detail?.logs || []" size="small">
          <el-table-column prop="action" label="动作" width="90" />
          <el-table-column prop="operator" label="操作人" width="90" />
          <el-table-column prop="remark" label="说明" />
          <el-table-column prop="created_at" label="时间" width="150" />
        </el-table>
      </div>
      <div style="margin-top:16px;display:flex;gap:8px">
        <el-button type="primary" size="small" @click="dispose(detail, 'HANDLE')">标记已处置</el-button>
        <el-button size="small" @click="dispose(detail, 'CLOSE')">关闭告警</el-button>
        <el-button size="small" @click="push(detail)">推送联动平台</el-button>
      </div>
    </el-drawer>

    <el-dialog v-model="ruleDialog" title="告警规则配置" width="760px">
      <div class="filter-bar">
        <el-input v-model="ruleForm.name" placeholder="规则名称" style="width:180px" />
        <el-select v-model="ruleForm.alertType" style="width:130px">
          <el-option v-for="(v, k) in typeMap" :key="k" :label="v" :value="k" />
        </el-select>
        <el-select v-model="ruleForm.deviceId" placeholder="关联点位" style="width:160px">
          <el-option v-for="d in devices" :key="d.id" :label="d.name" :value="d.id" />
        </el-select>
        <el-input-number v-model="ruleForm.threshold" :min="0" :max="1" :step="0.05" :precision="2" style="width:110px" />
        <el-select v-model="ruleForm.level" style="width:90px">
          <el-option label="高" value="HIGH" /><el-option label="中" value="MEDIUM" /><el-option label="低" value="LOW" />
        </el-select>
        <el-button type="primary" @click="addRule">新增规则</el-button>
      </div>
      <el-table :data="rules" size="small" max-height="340">
        <el-table-column prop="name" label="规则名称" min-width="150" />
        <el-table-column prop="device_name" label="关联点位" width="120" />
        <el-table-column label="类型" width="100"><template #default="{ row }">{{ typeMap[row.alert_type] || row.alert_type }}</template></el-table-column>
        <el-table-column prop="threshold" label="阈值" width="70" />
        <el-table-column prop="level" label="级别" width="70"><template #default="{ row }">{{ levelText(row.level) }}</template></el-table-column>
        <el-table-column prop="model_name" label="模型" width="90" />
        <el-table-column label="状态" width="70">
          <template #default="{ row }"><span class="pill-tag" :class="row.enabled === 1 ? 'green' : 'gray'">{{ row.enabled === 1 ? '启用' : '停用' }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }"><span class="link-btn danger" @click="removeRule(row)">删除</span></template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const rows = ref([])
const total = ref(0)
const stats = ref({})
const devices = ref([])
const loading = ref(false)
const query = reactive({ keyword: '', status: 'ALL', alertType: 'ALL', level: 'ALL', deviceId: null, page: 1, size: 10 })
const detailDrawer = ref(false)
const detail = ref(null)
const ruleDialog = ref(false)
const rules = ref([])
const ruleForm = reactive({ name: '', alertType: 'INTRUSION', deviceId: 1, threshold: 0.6, level: 'MEDIUM' })
const typeRef = ref(null)
const dayRef = ref(null)
let typeChart = null, dayChart = null

const typeMap = { INTRUSION: '区域入侵', CROSS_LINE: '越界检测', PERSON_VEHICLE: '人车检测', LOITER: '人员滞留', OCCLUSION: '镜头遮挡', ABNORMAL: '画面异常', OFFLINE: '设备离线', SMOKE: '烟火检测' }
const levelText = (l) => ({ HIGH: '高', MEDIUM: '中', LOW: '低' }[l] || l)
const levelClass = (l) => ({ HIGH: 'red', MEDIUM: 'orange', LOW: 'blue' }[l] || 'gray')
const statusText = (s) => ({ PENDING: '待处置', HANDLING: '处置中', HANDLED: '已处置', CLOSED: '已关闭' }[s] || s)
const statusClass = (s) => ({ PENDING: 'red', HANDLING: 'orange', HANDLED: 'green', CLOSED: 'gray' }[s] || 'gray')

async function loadEvents() {
  loading.value = true
  try {
    const data = await api.alertEvents(query)
    rows.value = data.rows || []
    total.value = data.total || 0
    stats.value = data
    devices.value = data.devices || []
  } finally { loading.value = false }
}
async function loadStats() {
  const s = await api.alertStats()
  await nextTick()
  if (typeRef.value) {
    if (!typeChart) typeChart = echarts.init(typeRef.value)
    const palette = ['#2563eb', '#f59e0b', '#10b981', '#dc2626', '#6d28d9', '#0ea5e9', '#8b5cf6', '#f97316']
    typeChart.setOption({
      tooltip: { trigger: 'item' },
      legend: { type: 'scroll', bottom: 0, textStyle: { fontSize: 11, color: '#64748b' } },
      series: [{ type: 'pie', radius: ['40%', '64%'], center: ['50%', '42%'], label: { formatter: '{b} {c}', fontSize: 10, color: '#475569' },
        data: (s.byType || []).map((x, i) => ({ name: typeMap[x.name] || x.name, value: x.value, itemStyle: { color: palette[i % palette.length] } })) }]
    })
  }
  if (dayRef.value) {
    if (!dayChart) dayChart = echarts.init(dayRef.value)
    dayChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 34, right: 12, top: 16, bottom: 24 },
      xAxis: { type: 'category', data: (s.byDay || []).map((x) => x.name), axisLabel: { color: '#94a3b8', fontSize: 10 } },
      yAxis: { type: 'value', axisLabel: { color: '#94a3b8', fontSize: 10 }, splitLine: { lineStyle: { color: '#f1f5f9' } } },
      series: [{ type: 'bar', barWidth: 16, data: (s.byDay || []).map((x) => x.value), itemStyle: { color: '#2563eb', borderRadius: [3, 3, 0, 0] } }]
    })
  }
}
function reset() { query.keyword = ''; query.status = 'ALL'; query.alertType = 'ALL'; query.level = 'ALL'; query.deviceId = null; query.page = 1; loadEvents() }
async function openDetail(row) {
  detail.value = await api.alertEventDetail(row.id)
  detailDrawer.value = true
}
async function dispose(row, action) {
  const label = { CONFIRM: '确认告警', HANDLE: '处置告警', CLOSE: '关闭告警' }[action]
  const { value } = await ElMessageBox.prompt('请填写处置说明', label, { inputValue: action === 'HANDLE' ? '已核实并处置' : '', confirmButtonText: '确认', cancelButtonText: '取消' })
  await api.disposeAlert(row.id, { action, remark: value || '' })
  ElMessage.success('处置成功')
  if (detailDrawer.value) detail.value = await api.alertEventDetail(row.id)
  loadEvents()
  loadStats()
}
async function push(row) {
  const res = await api.pushAlert(row.id)
  ElMessage.success(`已推送至 ${res.pushed} 个联动平台`)
  loadEvents()
}
async function loadRules() {
  rules.value = await api.alertRules()
}
async function addRule() {
  if (!ruleForm.name.trim()) return ElMessage.warning('请输入规则名称')
  await api.addAlertRule({ ...ruleForm })
  ElMessage.success('规则已新增')
  ruleForm.name = ''
  loadRules()
}
async function removeRule(row) {
  await ElMessageBox.confirm(`确认删除规则「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteAlertRule(row.id)
  ElMessage.success('已删除')
  loadRules()
}

onMounted(async () => {
  await loadEvents()
  await loadStats()
  await loadRules()
})
</script>
