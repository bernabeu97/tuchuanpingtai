<template>
  <div>
    <div class="page-head">
      <div>
        <h1>接口服务</h1>
        <p>提供视频流、告警事件、设备状态、用户权限 4 类开放接口，支持接入方凭证管理与调用审计</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="clientDialog = true"><el-icon><Plus /></el-icon>新增接入方</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">开放接口</div><div class="value">4<small>类</small></div><div class="hint">视频流 / 告警 / 设备 / 用户</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">接入方</div><div class="value">{{ clients.length }}<small>个</small></div><div class="hint">启用 {{ enabledClients }} 个</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">累计调用</div><div class="value">{{ totalCalls }}<small>次</small></div><div class="hint">含成功与鉴权失败</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">默认限流</div><div class="value">{{ rateLimit }}<small>次/分</small></div><div class="hint">按接入方配置</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">开放接口文档</span><span class="card-sub">基础路径 {{ docBase }} · 鉴权方式 appKey + appSecret</span></div>
      <div class="grid-2">
        <div v-for="ep in endpoints" :key="ep.path" style="border:1px solid var(--border);border-radius:8px;padding:14px 16px;margin-bottom:12px">
          <div style="display:flex;align-items:center;gap:8px;margin-bottom:6px">
            <span class="pill-tag green">GET</span>
            <span class="mono" style="font-weight:600">{{ docBase }}{{ ep.path }}</span>
          </div>
          <div style="font-size:12.5px;color:var(--text-2);margin-bottom:6px">{{ ep.desc }}</div>
          <div class="doc-box" style="padding:8px 10px;font-size:11px">{{ ep.example }}</div>
        </div>
      </div>
      <div class="filter-bar" style="margin-top:8px">
        <span class="muted">在线调试：</span>
        <el-select v-model="debug.clientId" placeholder="选择接入方" style="width:180px">
          <el-option v-for="c in clients" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="debug.api" style="width:140px">
          <el-option label="视频流接口" value="stream" /><el-option label="告警接口" value="alerts" />
          <el-option label="设备状态接口" value="devices" /><el-option label="用户权限接口" value="users" />
        </el-select>
        <el-input v-model="debug.deviceId" placeholder="deviceId（视频流必填）" style="width:170px" />
        <el-button type="primary" @click="runDebug">发起调用</el-button>
      </div>
      <div v-if="debugResult" class="doc-box" style="margin-top:8px;max-height:220px;overflow:auto">{{ debugResult }}</div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">接入方管理</span><span class="card-sub">appKey / appSecret 凭证</span></div>
      <el-table :data="clients" size="small">
        <el-table-column prop="name" label="接入方名称" min-width="150" />
        <el-table-column prop="app_key" label="appKey" width="190"><template #default="{ row }"><span class="mono">{{ row.app_key }}</span></template></el-table-column>
        <el-table-column label="appSecret" width="230">
          <template #default="{ row }">
            <span class="mono">{{ row.showSecret ? row.app_secret : '••••••••••••••••' }}</span>
            <span class="link-btn" style="margin-left:6px" @click="row.showSecret = !row.showSecret">{{ row.showSecret ? '隐藏' : '查看' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="接口范围" min-width="160">
          <template #default="{ row }">
            <span v-for="s in String(row.scopes || '').split(',')" :key="s" class="pill-tag blue" style="margin-right:4px">{{ scopeLabel(s) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="rate_limit" label="限流(次/分)" width="100" />
        <el-table-column prop="call_count" label="调用次数" width="90" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }"><span class="pill-tag" :class="row.status === 1 ? 'green' : 'gray'"><span class="dot"></span>{{ row.status === 1 ? '启用' : '停用' }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</span>
            <span class="link-btn danger" @click="remove(row)">删除</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">接口调用日志</span><span class="card-sub">最近 30 条</span></div>
      <el-table :data="callLogs" size="small">
        <el-table-column prop="created_at" label="时间" width="160" />
        <el-table-column prop="app_key" label="appKey" width="190"><template #default="{ row }"><span class="mono">{{ row.app_key }}</span></template></el-table-column>
        <el-table-column prop="api_name" label="接口" width="130" />
        <el-table-column prop="method" label="方法" width="70" />
        <el-table-column label="状态码" width="90">
          <template #default="{ row }"><span class="pill-tag" :class="row.status_code === 200 ? 'green' : 'red'">{{ row.status_code }}</span></template>
        </el-table-column>
        <el-table-column prop="cost_ms" label="耗时(ms)" width="90" />
        <el-table-column prop="ip" label="来源 IP" />
      </el-table>
    </div>

    <el-dialog v-model="clientDialog" title="新增接入方" width="460px">
      <el-form :model="clientForm" label-width="96px">
        <el-form-item label="接入方名称"><el-input v-model="clientForm.name" placeholder="如：集团视频中台" /></el-form-item>
        <el-form-item label="接口范围"><el-input v-model="clientForm.scopes" placeholder="stream,alert,device,user" /></el-form-item>
        <el-form-item label="限流(次/分)"><el-input-number v-model="clientForm.rateLimit" :min="1" :max="10000" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="clientDialog = false">取消</el-button>
        <el-button type="primary" @click="addClient">生成凭证</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const clients = ref([])
const callLogs = ref([])
const docs = ref([])
const clientDialog = ref(false)
const clientForm = reactive({ name: '', scopes: 'stream,alert,device,user', rateLimit: 60 })
const debug = reactive({ clientId: null, api: 'devices', deviceId: '1' })
const debugResult = ref('')

const docBase = computed(() => docs.value.find((d) => d.cfg_key === 'api.doc_base')?.cfg_value || '/api/open')
const rateLimit = computed(() => docs.value.find((d) => d.cfg_key === 'api.rate_limit')?.cfg_value || '60')
const enabledClients = computed(() => clients.value.filter((c) => c.status === 1).length)
const totalCalls = computed(() => callLogs.value.length)
const scopeLabel = (s) => ({ stream: '视频流', alert: '告警', device: '设备', user: '用户' }[s] || s)
const endpoints = [
  { path: '/stream?appKey=&appSecret=&deviceId=1&type=MAIN', desc: '获取设备视频流播放地址（主/子码流）', example: '{"code":200,"data":{"url":"rtsp://10.20.1.11:554/...","protocols":["RTSP","WEBRTC","HLS","HTTP-FLV"],"expiresIn":300}}' },
  { path: '/alerts?appKey=&appSecret=&status=PENDING', desc: '查询告警事件列表', example: '{"code":200,"data":{"total":50,"events":[{"alert_no":"ALT-...","alert_type":"INTRUSION","level":"HIGH"}]}}' },
  { path: '/devices?appKey=&appSecret=', desc: '查询设备状态与链路指标', example: '{"code":200,"data":{"total":24,"devices":[{"code":"CAM-001","status":"ONLINE","quality_score":95}]}}' },
  { path: '/users?appKey=&appSecret=', desc: '查询组织、角色与用户权限信息', example: '{"code":200,"data":{"orgs":[...],"roles":[...],"users":[...]}}' }
]

async function load() {
  const data = await api.openClients()
  clients.value = (data.clients || []).map((c) => ({ ...c, showSecret: false }))
  callLogs.value = data.callLogs || []
  docs.value = data.docs || []
  if (!debug.clientId && clients.value.length) debug.clientId = clients.value[0].id
}
async function addClient() {
  if (!clientForm.name.trim()) return ElMessage.warning('请输入接入方名称')
  const res = await api.addClient({ ...clientForm })
  ElMessage.success(`已生成凭证：${res.app_key}`)
  clientDialog.value = false
  clientForm.name = ''
  load()
}
async function toggle(row) {
  await api.toggleClient(row.id)
  ElMessage.success(row.status === 1 ? '已停用' : '已启用')
  load()
}
async function remove(row) {
  await ElMessageBox.confirm(`确认删除接入方「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteClient(row.id)
  ElMessage.success('已删除')
  load()
}
async function runDebug() {
  const client = clients.value.find((c) => c.id === debug.clientId)
  if (!client) return ElMessage.warning('请选择接入方')
  const params = { appKey: client.app_key, appSecret: client.app_secret }
  let res
  try {
    if (debug.api === 'stream') { if (!debug.deviceId) return ElMessage.warning('视频流接口需填写 deviceId'); res = await api.openStream({ ...params, deviceId: debug.deviceId }) }
    else if (debug.api === 'alerts') res = await api.openAlerts(params)
    else if (debug.api === 'devices') res = await api.openDevices(params)
    else res = await api.openUsers(params)
    debugResult.value = JSON.stringify(res, null, 2)
    ElMessage.success('调用成功')
    load()
  } catch (e) {
    debugResult.value = JSON.stringify({ error: e.message || '调用失败' }, null, 2)
  }
}

onMounted(load)
</script>
