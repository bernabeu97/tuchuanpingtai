<template>
  <div>
    <div class="page-head">
      <div>
        <h1>安全机制</h1>
        <p>接入鉴权、传输加密、访问控制、操作留痕与敏感数据导出审批，构建全链路安全防护</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openApply"><el-icon><Plus /></el-icon>发起导出审批</el-button>
      </div>
    </div>

    <div class="alert-strip">
      <span class="ico">🛡</span>
      <span>安全基线：视频流与接口调用采用 <b>TLS 1.2+</b> 加密通道；原始视频只读留存，增强仅作用于副本；敏感数据导出必须经安全审计员审批并全程留痕。</span>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">密码最小长度</div><div class="value">{{ policy.min_length || 8 }}<small>位</small></div><div class="hint">要求大小写+数字+符号</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">登录失败锁定</div><div class="value">{{ policy.max_retry || 5 }}<small>次</small></div><div class="hint">锁定 {{ policy.lock_minutes || 15 }} 分钟</div><div class="bar" style="background:#f59e0b"></div></div>
      <div class="kpi-card"><div class="label">会话超时</div><div class="value">{{ policy.session_timeout || 30 }}<small>分钟</small></div><div class="hint">无操作自动退出</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">待审批导出</div><div class="value" style="color:#d97706">{{ pendingApprovals }}<small>单</small></div><div class="hint">需安全审计员处理</div><div class="bar" style="background:#dc2626"></div></div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">登录安全策略</span><span class="card-sub">修改后立即生效</span></div>
        <el-form :model="form" label-width="130px" size="small">
          <el-form-item label="密码最小长度"><el-input-number v-model="form.minLength" :min="6" :max="20" /></el-form-item>
          <el-form-item label="要求复杂度"><el-switch v-model="form.requireComplex" :active-value="1" :inactive-value="0" active-text="强口令" inactive-text="普通" /></el-form-item>
          <el-form-item label="最大失败次数"><el-input-number v-model="form.maxRetry" :min="3" :max="10" /></el-form-item>
          <el-form-item label="锁定时长(分钟)"><el-input-number v-model="form.lockMinutes" :min="5" :max="60" /></el-form-item>
          <el-form-item label="会话超时(分钟)"><el-input-number v-model="form.sessionTimeout" :min="5" :max="120" /></el-form-item>
          <el-form-item label="审计日志保留(天)"><el-input-number v-model="form.auditRetentionDays" :min="90" :max="365" /></el-form-item>
          <el-form-item><el-button type="primary" @click="savePolicy">保存策略</el-button></el-form-item>
        </el-form>
      </div>

      <div class="card">
        <div class="card-head"><span class="card-title">传输加密与安全配置</span><span class="card-sub">系统参数</span></div>
        <el-table :data="crypto" size="small">
          <el-table-column prop="cfg_key" label="配置项" width="190" />
          <el-table-column prop="remark" label="说明" min-width="200" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <span class="pill-tag" :class="String(row.cfg_value) === 'true' ? 'green' : 'gray'"><span class="dot"></span>{{ String(row.cfg_value) === 'true' ? '已开启' : '未开启' }}</span>
            </template>
          </el-table-column>
        </el-table>
        <div style="margin-top:14px">
          <div class="card-title" style="margin-bottom:8px">近 7 日登录统计</div>
          <div ref="loginChartRef" style="height:150px"></div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">访问控制（角色数据权限）</span><span class="card-sub">菜单权限 + 数据范围</span></div>
      <el-table :data="acl" size="small">
        <el-table-column prop="role_name" label="角色" width="140" />
        <el-table-column prop="role_code" label="角色编码" width="120" />
        <el-table-column label="数据范围" width="130">
          <template #default="{ row }"><span class="pill-tag blue">{{ scopeText(row.data_scope) }}</span></template>
        </el-table-column>
        <el-table-column prop="menu_count" label="已授权菜单数" width="120" />
        <el-table-column label="说明" min-width="200">
          <template #default="{ row }">{{ row.data_scope === 'ALL' ? '可查看全部组织数据' : '仅可查看授权组织数据' }}</template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">导出审批单</span><span class="card-sub">原始录像 / 截图 / 数据导出均需审批</span></div>
      <el-table :data="approvals" size="small">
        <el-table-column prop="title" label="申请标题" min-width="180" />
        <el-table-column label="类型" width="96">
          <template #default="{ row }"><span class="pill-tag" :class="typeClass(row.export_type)">{{ typeText(row.export_type) }}</span></template>
        </el-table-column>
        <el-table-column prop="applicant" label="申请人" width="90" />
        <el-table-column prop="reason" label="申请原因" min-width="140" show-overflow-tooltip />
        <el-table-column prop="scope" label="导出范围" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <span class="pill-tag" :class="approvalClass(row.status)"><span class="dot"></span>{{ approvalText(row.status) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="created_at" label="申请时间" width="150" />
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <span class="link-btn" @click="doApprove(row)">通过</span>
              <span class="link-btn danger" @click="doReject(row)">驳回</span>
            </template>
            <span v-else class="muted">已处理</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">最近登录失败记录</span><span class="card-sub">异常登录审计</span></div>
      <el-table :data="recentFail" size="small">
        <el-table-column prop="username" label="账号" width="120" />
        <el-table-column prop="detail" label="结果说明" />
        <el-table-column prop="ip" label="来源 IP" width="140" />
        <el-table-column prop="created_at" label="时间" width="170" />
      </el-table>
    </div>

    <el-dialog v-model="applyDialog" title="发起导出审批" width="520px">
      <el-form :model="applyForm" label-width="96px">
        <el-form-item label="申请标题"><el-input v-model="applyForm.title" placeholder="如：周界事件取证导出" /></el-form-item>
        <el-form-item label="导出类型">
          <el-select v-model="applyForm.exportType" style="width:100%">
            <el-option label="录像片段" value="RECORD" /><el-option label="抓拍截图" value="SNAPSHOT" />
            <el-option label="告警数据" value="DATA" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请原因"><el-input v-model="applyForm.reason" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="导出范围"><el-input v-model="applyForm.scope" placeholder="点位、时间范围、条数" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyDialog = false">取消</el-button>
        <el-button type="primary" @click="submitApply">提交审批</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const policy = ref({})
const form = reactive({ minLength: 8, requireComplex: 1, maxRetry: 5, lockMinutes: 15, sessionTimeout: 30, auditRetentionDays: 180 })
const crypto = ref([])
const acl = ref([])
const approvals = ref([])
const recentFail = ref([])
const loginStats = ref([])
const loginChartRef = ref(null)
let loginChart = null
const applyDialog = ref(false)
const applyForm = reactive({ title: '', exportType: 'RECORD', reason: '', scope: '' })

const pendingApprovals = computed(() => approvals.value.filter((a) => a.status === 'PENDING').length)
const scopeText = (s) => ({ ALL: '全部数据', ORG: '本组织数据', CUSTOM: '自定义范围' }[s] || s)
const typeText = (t) => ({ RECORD: '录像', SNAPSHOT: '截图', DATA: '数据' }[t] || t)
const typeClass = (t) => ({ RECORD: 'blue', SNAPSHOT: 'purple', DATA: 'green' }[t] || 'gray')
const approvalText = (s) => ({ PENDING: '待审批', APPROVED: '已通过', REJECTED: '已驳回' }[s] || s)
const approvalClass = (s) => ({ PENDING: 'orange', APPROVED: 'green', REJECTED: 'red' }[s] || 'gray')

async function load() {
  const data = await api.securityOverview()
  policy.value = data.policy || {}
  Object.assign(form, {
    minLength: policy.value.min_length, requireComplex: policy.value.require_complex,
    maxRetry: policy.value.max_retry, lockMinutes: policy.value.lock_minutes,
    sessionTimeout: policy.value.session_timeout, auditRetentionDays: policy.value.audit_retention_days
  })
  crypto.value = data.crypto || []
  acl.value = data.acl || []
  approvals.value = data.approvals || []
  recentFail.value = data.recentFail || []
  loginStats.value = data.loginStats || []
  await nextTick()
  renderLoginChart()
}

function renderLoginChart() {
  if (!loginChartRef.value) return
  if (!loginChart) loginChart = echarts.init(loginChartRef.value)
  loginChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['登录总数', '失败次数'], top: 0, textStyle: { fontSize: 11, color: '#64748b' } },
    grid: { left: 34, right: 12, top: 30, bottom: 22 },
    xAxis: { type: 'category', data: loginStats.value.map((s) => s.d), axisLabel: { color: '#94a3b8', fontSize: 10 } },
    yAxis: { type: 'value', axisLabel: { color: '#94a3b8', fontSize: 10 }, splitLine: { lineStyle: { color: '#f1f5f9' } } },
    series: [
      { name: '登录总数', type: 'bar', barWidth: 12, data: loginStats.value.map((s) => s.total), itemStyle: { color: '#2563eb', borderRadius: [3, 3, 0, 0] } },
      { name: '失败次数', type: 'bar', barWidth: 12, data: loginStats.value.map((s) => s.fail || 0), itemStyle: { color: '#f59e0b', borderRadius: [3, 3, 0, 0] } }
    ]
  })
}

async function savePolicy() {
  await api.securityPolicy({ ...form })
  ElMessage.success('登录安全策略已保存')
  load()
}
function openApply() {
  applyForm.title = ''; applyForm.exportType = 'RECORD'; applyForm.reason = ''; applyForm.scope = ''
  applyDialog.value = true
}
async function submitApply() {
  if (!applyForm.title.trim()) return ElMessage.warning('请填写申请标题')
  await api.createApproval({ ...applyForm })
  ElMessage.success('导出审批申请已提交')
  applyDialog.value = false
  load()
}
async function doApprove(row) {
  const { value } = await ElMessageBox.prompt('请输入审批意见（可选）', '审批通过', { inputValue: '同意导出', confirmButtonText: '确认通过', cancelButtonText: '取消' })
  await api.approve(row.id, { remark: value || '' })
  ElMessage.success('已通过')
  load()
}
async function doReject(row) {
  const { value } = await ElMessageBox.prompt('请填写驳回原因', '驳回申请', { inputValue: '', confirmButtonText: '确认驳回', cancelButtonText: '取消' })
  await api.reject(row.id, { remark: value || '' })
  ElMessage.success('已驳回')
  load()
}

onMounted(load)
</script>
