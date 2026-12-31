<template>
  <div>
    <div class="page-head">
      <div>
        <h1>系统运维</h1>
        <p>服务运行状态监控、180 天操作日志审计、系统参数配置与配置备份</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="doBackup"><el-icon><FolderOpened /></el-icon>立即备份配置</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">运行中服务</div><div class="value" style="color:#059669">{{ upCount }}/{{ services.length }}<small>个</small></div><div class="hint">核心服务健康</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">在线设备</div><div class="value">{{ devices.online || 0 }}<small>/ {{ devices.total || 0 }} 台</small></div><div class="hint">离线 {{ devices.offline || 0 }} · 告警 {{ devices.alarm || 0 }}</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">待处置告警</div><div class="value" style="color:#dc2626">{{ alerts.pending || 0 }}<small>条</small></div><div class="hint">累计 {{ alerts.total || 0 }} 条</div><div class="bar" style="background:#dc2626"></div></div>
      <div class="kpi-card"><div class="label">审计日志保留</div><div class="value">{{ retentionDays }}<small>天</small></div><div class="hint">满足不少于 180 天要求</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">服务运行状态</span><span class="card-sub">微服务健康检查</span></div>
      <el-table :data="services" size="small">
        <el-table-column prop="name" label="服务名称" min-width="150" />
        <el-table-column prop="code" label="服务标识" width="180"><template #default="{ row }"><span class="mono">{{ row.code }}</span></template></el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><span class="pill-tag" :class="row.status === 'UP' ? 'green' : 'red'"><span class="dot"></span>{{ row.status === 'UP' ? '运行中' : '异常' }}</span></template>
        </el-table-column>
        <el-table-column label="CPU" width="150">
          <template #default="{ row }"><el-progress :percentage="Math.round(row.cpu_percent)" :stroke-width="7" :color="row.cpu_percent > 70 ? '#dc2626' : '#2563eb'" /></template>
        </el-table-column>
        <el-table-column label="内存" width="150">
          <template #default="{ row }"><el-progress :percentage="Math.round(row.mem_percent)" :stroke-width="7" :color="row.mem_percent > 70 ? '#f59e0b' : '#10b981'" /></template>
        </el-table-column>
        <el-table-column label="运行时长" width="110"><template #default="{ row }">{{ row.uptime_hours }} 小时</template></el-table-column>
        <el-table-column prop="version" label="版本" width="80" />
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }"><span class="link-btn" @click="restart(row)">重启服务</span></template>
        </el-table-column>
      </el-table>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">系统参数</span><span class="card-sub">可在线修改</span></div>
        <el-table :data="configs" size="small" max-height="320">
          <el-table-column prop="cfg_key" label="参数键" width="190"><template #default="{ row }"><span class="mono">{{ row.cfg_key }}</span></template></el-table-column>
          <el-table-column label="参数值" width="130">
            <template #default="{ row }"><el-input v-model="row.cfg_value" size="small" /></template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="70">
            <template #default="{ row }"><span class="link-btn" @click="saveConfig(row)">保存</span></template>
          </el-table-column>
        </el-table>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">配置备份记录</span><span class="card-sub">最近 10 次</span></div>
        <el-table :data="backups" size="small" max-height="320">
          <el-table-column prop="name" label="备份名称" min-width="170" />
          <el-table-column label="类型" width="70"><template #default="{ row }">{{ row.backup_type === 'CONFIG' ? '配置' : '数据' }}</template></el-table-column>
          <el-table-column label="大小" width="80"><template #default="{ row }">{{ (row.size_kb / 1024).toFixed(1) }} MB</template></el-table-column>
          <el-table-column label="状态" width="70"><template #default="{ row }"><span class="pill-tag" :class="row.status === 'SUCCESS' ? 'green' : 'red'">{{ row.status === 'SUCCESS' ? '成功' : '失败' }}</span></template></el-table-column>
          <el-table-column prop="created_at" label="时间" width="150" />
        </el-table>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <span class="card-title">操作日志审计</span>
        <span class="card-sub">保留不少于 {{ retentionDays }} 天 · 共 {{ logTotal }} 条</span>
      </div>
      <div class="filter-bar">
        <el-input v-model="logQuery.keyword" placeholder="用户 / 动作 / 对象" style="width:190px" clearable @keyup.enter="loadLogs" />
        <el-select v-model="logQuery.module" style="width:140px" @change="loadLogs">
          <el-option label="全部模块" value="ALL" />
          <el-option v-for="m in modules" :key="m.module" :label="m.module" :value="m.module" />
        </el-select>
        <el-select v-model="logQuery.result" style="width:110px" @change="loadLogs">
          <el-option label="全部结果" value="ALL" /><el-option label="成功" value="SUCCESS" /><el-option label="失败" value="FAIL" />
        </el-select>
        <el-date-picker v-model="logDates" type="daterange" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" style="width:250px" @change="onLogDate" />
        <el-button type="primary" @click="loadLogs">查询</el-button>
        <el-button @click="resetLogs">重置</el-button>
      </div>
      <el-table :data="logs" size="small" v-loading="logLoading">
        <el-table-column prop="created_at" label="时间" width="160" />
        <el-table-column prop="username" label="操作人" width="96" />
        <el-table-column prop="module" label="模块" width="120" />
        <el-table-column prop="action" label="动作" width="130" />
        <el-table-column prop="target" label="操作对象" min-width="160" show-overflow-tooltip />
        <el-table-column prop="detail" label="详情" min-width="180" show-overflow-tooltip />
        <el-table-column prop="ip" label="来源 IP" width="120" />
        <el-table-column label="结果" width="80">
          <template #default="{ row }"><span class="pill-tag" :class="row.result === 'SUCCESS' ? 'green' : 'red'">{{ row.result === 'SUCCESS' ? '成功' : '失败' }}</span></template>
        </el-table-column>
      </el-table>
      <div style="display:flex;justify-content:flex-end;margin-top:12px">
        <el-pagination background layout="total, prev, pager, next" :total="logTotal" :page-size="logQuery.size" :current-page="logQuery.page" @current-change="(p) => { logQuery.page = p; loadLogs() }" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const services = ref([])
const storage = ref([])
const devices = ref({})
const alerts = ref({})
const backups = ref([])
const configs = ref([])
const linkSummary = ref({})
const retentionDays = ref(180)
const logs = ref([])
const logTotal = ref(0)
const modules = ref([])
const logLoading = ref(false)
const logQuery = reactive({ keyword: '', module: 'ALL', result: 'ALL', page: 1, size: 10 })
const logDates = ref([])

const upCount = computed(() => services.value.filter((s) => s.status === 'UP').length)

async function load() {
  const data = await api.opsOverview()
  services.value = data.services || []
  storage.value = data.storage || []
  devices.value = data.devices || {}
  alerts.value = data.alerts || {}
  backups.value = data.backups || []
  configs.value = data.configs || []
  linkSummary.value = data.linkSummary || {}
  await loadLogs()
}
async function loadLogs() {
  logLoading.value = true
  try {
    const params = { ...logQuery }
    if (logDates.value && logDates.value.length === 2) { params.startDate = logDates.value[0]; params.endDate = logDates.value[1] }
    const data = await api.opsLogs(params)
    logs.value = data.rows || []
    logTotal.value = data.total || 0
    modules.value = data.modules || []
    if (data.retentionDays?.v) retentionDays.value = data.retentionDays.v
  } finally { logLoading.value = false }
}
function onLogDate() { logQuery.page = 1; loadLogs() }
function resetLogs() { logQuery.keyword = ''; logQuery.module = 'ALL'; logQuery.result = 'ALL'; logQuery.page = 1; logDates.value = []; loadLogs() }
async function saveConfig(row) {
  await api.saveConfig({ cfgKey: row.cfg_key, cfgValue: row.cfg_value, remark: row.remark })
  ElMessage.success(`参数 ${row.cfg_key} 已保存`)
}
async function restart(row) {
  await ElMessageBox.confirm(`确认重启服务「${row.name}」？`, '服务重启', { type: 'warning' })
  await api.restartService(row.id)
  ElMessage.success('服务已重启')
  load()
}
async function doBackup() {
  const res = await api.backup({ backupType: 'CONFIG' })
  ElMessage.success(`配置备份完成：${res.name}`)
  load()
}

onMounted(load)
</script>
