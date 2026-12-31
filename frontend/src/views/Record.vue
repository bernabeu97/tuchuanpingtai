<template>
  <div>
    <div class="page-head">
      <div>
        <h1>录像管理</h1>
        <p>录像计划配置、录像检索回放、倍速与时间轴定位，敏感片段导出需经审批</p>
      </div>
      <div>
        <el-button @click="openAdd"><el-icon><Plus /></el-icon>新增录像计划</el-button>
        <el-button type="primary" @click="loadRecords">查询录像</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">录像计划</div><div class="value">{{ plans.length }}<small>个</small></div><div class="hint">启用 {{ enabledPlans }} 个</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">录像文件总数</div><div class="value">{{ total }}<small>条</small></div><div class="hint">近 72 小时滚动录像</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">存储节点</div><div class="value">{{ storage.length }}<small>个</small></div><div class="hint">已用 {{ storageUsed }} TB</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">事件录像占比</div><div class="value">{{ eventPercent }}<small>%</small></div><div class="hint">告警触发录像</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="card-head">
        <span class="card-title">录像计划</span>
        <span class="card-sub">按分组/点位与时段配置连续、定时或事件录像</span>
      </div>
      <el-table :data="plans" size="small">
        <el-table-column prop="name" label="计划名称" min-width="160" />
        <el-table-column label="适用对象" width="130">
          <template #default="{ row }">{{ row.device_name || row.group_name || '全部' }}</template>
        </el-table-column>
        <el-table-column prop="week_days" label="执行日" width="130">
          <template #default="{ row }">{{ weekLabel(row.week_days) }}</template>
        </el-table-column>
        <el-table-column label="时段" width="120">
          <template #default="{ row }">{{ row.start_time }} - {{ row.end_time }}</template>
        </el-table-column>
        <el-table-column label="录像类型" width="100">
          <template #default="{ row }"><span class="pill-tag" :class="typeClass(row.record_type)">{{ typeText(row.record_type) }}</span></template>
        </el-table-column>
        <el-table-column label="保存天数" width="90"><template #default="{ row }">{{ row.retention_days }} 天</template></el-table-column>
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.enabled === 1 ? 'green' : 'gray'"><span class="dot"></span>{{ row.enabled === 1 ? '启用' : '停用' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="togglePlan(row)">{{ row.enabled === 1 ? '停用' : '启用' }}</span>
            <span class="link-btn" @click="editPlan(row)">编辑</span>
            <span class="link-btn danger" @click="removePlan(row)">删除</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">录像检索</span><span class="card-sub">按点位、日期、类型检索</span></div>
      <div class="filter-bar">
        <el-select v-model="query.deviceId" placeholder="全部点位" clearable style="width:190px" @change="loadRecords">
          <el-option v-for="d in devices" :key="d.id" :label="`${d.code} · ${d.name}`" :value="d.id" />
        </el-select>
        <el-date-picker v-model="dateRange" type="daterange" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" style="width:260px" @change="onDateChange" />
        <el-select v-model="query.recordType" style="width:130px" @change="loadRecords">
          <el-option label="全部类型" value="ALL" /><el-option label="连续录像" value="CONTINUOUS" /><el-option label="定时录像" value="SCHEDULE" /><el-option label="事件录像" value="EVENT" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="文件名 / 点位名称" style="width:200px" clearable @keyup.enter="loadRecords" />
        <el-button type="primary" @click="loadRecords">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>

      <el-table :data="records" size="small" v-loading="loading">
        <el-table-column prop="file_name" label="文件名" min-width="220">
          <template #default="{ row }"><span class="mono">{{ row.file_name }}</span></template>
        </el-table-column>
        <el-table-column prop="device_name" label="点位名称" width="140" />
        <el-table-column label="开始时间" width="160"><template #default="{ row }">{{ row.start_time }}</template></el-table-column>
        <el-table-column label="时长" width="90"><template #default="{ row }">{{ durationText(row.duration_sec) }}</template></el-table-column>
        <el-table-column label="大小" width="80"><template #default="{ row }">{{ row.size_mb }} MB</template></el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }"><span class="pill-tag" :class="typeClass(row.record_type)">{{ typeText(row.record_type) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="86">
          <template #default="{ row }"><span class="pill-tag" :class="row.status === 'READY' ? 'green' : 'orange'">{{ row.status === 'READY' ? '可回放' : row.status }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="play(row)">回放</span>
            <span class="link-btn" @click="exportRec(row)">导出</span>
            <span class="link-btn" @click="showTimeline(row)">定位</span>
          </template>
        </el-table-column>
      </el-table>
      <div style="display:flex;justify-content:flex-end;margin-top:12px">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="query.size" :current-page="query.page" @current-change="(p) => { query.page = p; loadRecords() }" />
      </div>
    </div>

    <el-drawer v-model="playDrawer" :title="`录像回放 · ${playing?.file_name || ''}`" size="620px">
      <div v-if="playing">
        <div class="video-tile" style="margin-bottom:14px">
          <div style="position:absolute;inset:0;background:linear-gradient(135deg,#0b1220,#1b2f52)"></div>
          <div style="position:absolute;inset:0;display:flex;align-items:center;justify-content:center;flex-direction:column;color:#94a3b8;gap:8px">
            <el-icon :size="30" color="#334155"><VideoPlay /></el-icon>
            <span>录像回放 · {{ playing.device_name }} · {{ playing.record_type }}</span>
            <span class="mono" style="color:#64748b;font-size:11px">{{ playing.storage_path }}{{ playing.file_name }}</span>
          </div>
          <div class="corner">{{ playing.device_name }}</div>
          <div class="corner-r">{{ playing.start_time }}</div>
        </div>
        <div class="filter-bar">
          <span class="muted">倍速</span>
          <div class="chip-tabs">
            <span v-for="s in [0.5, 1, 2, 4, 8]" :key="s" class="chip-tab" :class="{ active: speed === s }" @click="speed = s">{{ s }}x</span>
          </div>
          <span class="grow"></span>
          <span class="muted">当前：{{ speed }}x</span>
        </div>
        <div class="card-sub" style="margin:12px 0 4px">时间轴定位（24 小时）</div>
        <div class="timeline">
          <div v-for="h in 24" :key="h" class="tick" :style="{ left: (h / 24 * 100) + '%' }"></div>
          <div v-for="(seg, i) in segments" :key="i" class="seg" :class="{ event: seg.event }" :style="{ left: seg.left + '%', width: seg.width + '%' }"></div>
          <div v-for="h in [0, 6, 12, 18, 24]" :key="'l' + h" class="lbl" :style="{ left: (h / 24 * 100) + '%' }">{{ String(h).padStart(2, '0') }}:00</div>
        </div>
        <div style="margin-top:12px">
          <el-slider v-model="progress" :max="100" :format-tooltip="(v) => v + '%'" />
        </div>
        <div class="kv">
          <span class="k">开始时间</span><span class="v">{{ playing.start_time }}</span>
          <span class="k">结束时间</span><span class="v">{{ playing.end_time }}</span>
          <span class="k">时长</span><span class="v">{{ durationText(playing.duration_sec) }}</span>
          <span class="k">存储路径</span><span class="v mono">{{ playing.storage_path }}</span>
          <span class="k">取证提示</span><span class="v">回放与导出均记录审计日志；原始录像只读留存</span>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="planDialog" :title="planEditing ? '编辑录像计划' : '新增录像计划'" width="520px">
      <el-form :model="planForm" label-width="96px">
        <el-form-item label="计划名称"><el-input v-model="planForm.name" /></el-form-item>
        <el-form-item label="适用对象">
          <el-select v-model="planForm.deviceGroupId" style="width:100%">
            <el-option v-for="g in groups" :key="g.id" :label="g.name" :value="g.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="执行日"><el-input v-model="planForm.weekDays" placeholder="1,2,3,4,5,6,7" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="开始时间"><el-input v-model="planForm.startTime" placeholder="00:00" /></el-form-item>
          <el-form-item label="结束时间"><el-input v-model="planForm.endTime" placeholder="23:59" /></el-form-item>
        </div>
        <el-form-item label="录像类型">
          <el-select v-model="planForm.recordType" style="width:100%">
            <el-option label="连续录像" value="CONTINUOUS" /><el-option label="定时录像" value="SCHEDULE" /><el-option label="事件录像" value="EVENT" />
          </el-select>
        </el-form-item>
        <el-form-item label="保存天数"><el-input-number v-model="planForm.retentionDays" :min="1" :max="180" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="planDialog = false">取消</el-button>
        <el-button type="primary" @click="savePlan">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const plans = ref([])
const groups = ref([])
const devices = ref([])
const records = ref([])
const total = ref(0)
const storage = ref([])
const loading = ref(false)
const query = reactive({ deviceId: null, recordType: 'ALL', keyword: '', page: 1, size: 10 })
const dateRange = ref([])
const planDialog = ref(false)
const planEditing = ref(false)
const planForm = reactive({ name: '', deviceGroupId: 1, weekDays: '1,2,3,4,5,6,7', startTime: '00:00', endTime: '23:59', recordType: 'CONTINUOUS', retentionDays: 30, enabled: 1 })
const playDrawer = ref(false)
const playing = ref(null)
const speed = ref(1)
const progress = ref(0)

const enabledPlans = computed(() => plans.value.filter((p) => p.enabled === 1).length)
const storageUsed = computed(() => storage.value.reduce((s, n) => s + Number(n.used_tb || 0), 0).toFixed(1))
const eventPercent = computed(() => {
  if (!records.value.length) return 0
  return Math.round(records.value.filter((r) => r.record_type === 'EVENT').length * 100 / records.value.length)
})
const segments = computed(() => {
  const segs = []
  for (let i = 0; i < 6; i++) {
    const left = (i * 4 + 0.5) / 24 * 100
    segs.push({ left, width: 2.6 / 24 * 100, event: i % 3 === 1 })
  }
  return segs
})

const typeText = (t) => ({ CONTINUOUS: '连续录像', SCHEDULE: '定时录像', EVENT: '事件录像' }[t] || t)
const typeClass = (t) => ({ CONTINUOUS: 'blue', SCHEDULE: 'purple', EVENT: 'orange' }[t] || 'gray')
const weekLabel = (w) => {
  const map = { 1: '一', 2: '二', 3: '三', 4: '四', 5: '五', 6: '六', 7: '日' }
  const arr = String(w || '').split(',').filter(Boolean)
  return arr.length === 7 ? '每天' : '周' + arr.map((x) => map[x] || x).join('、')
}
const durationText = (s) => {
  const sec = Number(s || 0)
  const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), r = sec % 60
  return h > 0 ? `${h}小时${m}分` : `${m}分${r}秒`
}

async function loadPlans() { plans.value = await api.recordPlans() }
async function loadRecords() {
  loading.value = true
  try {
    const params = { ...query }
    if (dateRange.value && dateRange.value.length === 2) {
      params.startDate = dateRange.value[0]; params.endDate = dateRange.value[1]
    }
    const data = await api.recordings(params)
    records.value = data.rows || []
    total.value = data.total || 0
    storage.value = data.storage || []
    devices.value = data.devices || []
  } finally { loading.value = false }
}
function onDateChange() { query.page = 1; loadRecords() }
function resetQuery() { query.deviceId = null; query.recordType = 'ALL'; query.keyword = ''; query.page = 1; dateRange.value = []; loadRecords() }

function editPlan(row) {
  planEditing.value = true
  Object.assign(planForm, { id: row.id, name: row.name, deviceGroupId: row.device_group_id || 1, weekDays: row.week_days, startTime: row.start_time, endTime: row.end_time, recordType: row.record_type, retentionDays: row.retention_days, enabled: row.enabled })
  planDialog.value = true
}
function openAdd() {
  planEditing.value = false
  Object.assign(planForm, { name: '', deviceGroupId: 1, weekDays: '1,2,3,4,5,6,7', startTime: '00:00', endTime: '23:59', recordType: 'CONTINUOUS', retentionDays: 30, enabled: 1 })
  planDialog.value = true
}
async function savePlan() {
  if (!planForm.name.trim()) return ElMessage.warning('请输入计划名称')
  if (planEditing.value) await api.updateRecordPlan(planForm.id, planForm)
  else await api.addRecordPlan(planForm)
  ElMessage.success('保存成功')
  planDialog.value = false
  loadPlans()
}
async function togglePlan(row) {
  await api.updateRecordPlan(row.id, { ...row, enabled: row.enabled === 1 ? 0 : 1 })
  ElMessage.success(row.enabled === 1 ? '已停用' : '已启用')
  loadPlans()
}
async function removePlan(row) {
  await ElMessageBox.confirm(`确认删除录像计划「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteRecordPlan(row.id)
  ElMessage.success('已删除')
  loadPlans()
}
function play(row) {
  playing.value = row; speed.value = 1; progress.value = 0; playDrawer.value = true
}
async function exportRec(row) {
  const { value } = await ElMessageBox.prompt('请填写导出原因（导出需经安全审计员审批）', '申请录像导出', { inputValue: '事件取证需要', confirmButtonText: '提交申请', cancelButtonText: '取消' })
  const res = await api.exportRecord({ recordingId: row.id, reason: value || '取证导出' })
  ElMessage.success(res.message || '导出申请已提交审批')
}
function showTimeline(row) {
  playing.value = row; progress.value = 35; playDrawer.value = true
}

onMounted(async () => {
  await loadPlans()
  await loadRecords()
})
</script>
