<template>
  <div>
    <div class="page-head">
      <div>
        <h1>平台联动</h1>
        <p>告警事件与设备状态推送至第三方平台，支持 Webhook / HTTP 等联动方式，推送结果可追溯</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openAdd"><el-icon><Plus /></el-icon>新增联动平台</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">联动平台</div><div class="value">{{ platforms.length }}<small>个</small></div><div class="hint">已配置联动目标</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">已连接</div><div class="value" style="color:#059669">{{ connectedCount }}<small>个</small></div><div class="hint">可正常推送</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">累计推送</div><div class="value">{{ stats.total || 0 }}<small>次</small></div><div class="hint">成功 {{ stats.success || 0 }} · 失败 {{ stats.fail || 0 }}</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">待推送告警</div><div class="value" style="color:#d97706">{{ unpushed }}<small>条</small></div><div class="hint">尚未推送至联动平台</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">联动平台配置</span><span class="card-sub">启用后可接收告警推送</span></div>
      <el-table :data="platforms" size="small">
        <el-table-column prop="name" label="平台名称" min-width="150" />
        <el-table-column prop="endpoint" label="推送地址" min-width="260" show-overflow-tooltip>
          <template #default="{ row }"><span class="mono">{{ row.endpoint }}</span></template>
        </el-table-column>
        <el-table-column label="方式" width="90">
          <template #default="{ row }"><span class="pill-tag blue">{{ row.link_type }}</span></template>
        </el-table-column>
        <el-table-column label="事件类型" width="180">
          <template #default="{ row }">
            <span v-for="t in String(row.event_types || '').split(',')" :key="t" class="pill-tag gray" style="margin-right:4px">{{ eventLabel(t) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.status === 'CONNECTED' ? 'green' : 'red'"><span class="dot"></span>{{ row.status === 'CONNECTED' ? '已连接' : '未连接' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="push_count" label="推送次数" width="90" />
        <el-table-column prop="fail_count" label="失败次数" width="90" />
        <el-table-column prop="last_push_at" label="最近推送" width="150" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="test(row)">测试</span>
            <span class="link-btn" @click="toggle(row)">{{ row.status === 'CONNECTED' ? '断开' : '连接' }}</span>
            <span class="link-btn" @click="openEdit(row)">编辑</span>
            <span class="link-btn danger" @click="remove(row)">删除</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">联动规则（告警触发源）</span><span class="card-sub">前 10 条告警规则</span></div>
        <el-table :data="rules" size="small">
          <el-table-column prop="name" label="规则名称" min-width="140" />
          <el-table-column prop="device_name" label="关联点位" width="120" />
          <el-table-column label="类型" width="100">
            <template #default="{ row }"><span class="pill-tag orange">{{ alertLabel(row.alert_type) }}</span></template>
          </el-table-column>
          <el-table-column label="级别" width="80">
            <template #default="{ row }"><span class="pill-tag" :class="levelClass(row.level)">{{ levelText(row.level) }}</span></template>
          </el-table-column>
        </el-table>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">推送记录</span><span class="card-sub">最新 20 条</span></div>
        <el-table :data="pushLogs" size="small" max-height="300">
          <el-table-column prop="platform_name" label="平台" width="130" />
          <el-table-column prop="alert_no" label="告警编号" width="140" />
          <el-table-column prop="detail" label="结果说明" min-width="140" />
          <el-table-column label="状态" width="86">
            <template #default="{ row }">
              <span class="pill-tag" :class="row.status === 'SUCCESS' ? 'green' : 'red'">{{ row.status === 'SUCCESS' ? '成功' : '失败' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="response_ms" label="耗时(ms)" width="80" />
        </el-table>
      </div>
    </div>

    <el-dialog v-model="dialog" :title="editing ? '编辑联动平台' : '新增联动平台'" width="520px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="平台名称"><el-input v-model="form.name" placeholder="如：集团应急指挥平台" /></el-form-item>
        <el-form-item label="推送地址"><el-input v-model="form.endpoint" placeholder="https://example.internal/api/alert/push" /></el-form-item>
        <el-form-item label="联动方式">
          <el-select v-model="form.linkType" style="width:100%">
            <el-option label="Webhook" value="WEBHOOK" /><el-option label="HTTP" value="HTTP" /><el-option label="MQ" value="MQ" />
          </el-select>
        </el-form-item>
        <el-form-item label="事件类型"><el-input v-model="form.eventTypes" placeholder="ALL 或 INTRUSION,CROSS_LINE,OFFLINE" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const platforms = ref([])
const pushLogs = ref([])
const stats = ref({})
const rules = ref([])
const unpushed = ref(0)
const dialog = ref(false)
const editing = ref(false)
const form = reactive({ name: '', endpoint: '', linkType: 'WEBHOOK', eventTypes: 'ALL', status: 'CONNECTED', remark: '' })

const connectedCount = computed(() => platforms.value.filter((p) => p.status === 'CONNECTED').length)

const eventLabel = (t) => ({ ALL: '全部', INTRUSION: '区域入侵', CROSS_LINE: '越界', OFFLINE: '设备离线', ABNORMAL: '画面异常', SMOKE: '烟火' }[t] || t)
const alertLabel = (t) => ({ INTRUSION: '区域入侵', CROSS_LINE: '越界检测', PERSON_VEHICLE: '人车检测', LOITER: '人员滞留', OCCLUSION: '镜头遮挡', ABNORMAL: '画面异常', OFFLINE: '设备离线', SMOKE: '烟火检测' }[t] || t)
const levelText = (l) => ({ HIGH: '高', MEDIUM: '中', LOW: '低' }[l] || l)
const levelClass = (l) => ({ HIGH: 'red', MEDIUM: 'orange', LOW: 'blue' }[l] || 'gray')

async function load() {
  const data = await api.linkageOverview()
  platforms.value = data.platforms || []
  pushLogs.value = data.pushLogs || []
  stats.value = data.stats || {}
  rules.value = data.rules || []
  unpushed.value = data.unpushed || 0
}
function openAdd() {
  editing.value = false
  Object.assign(form, { name: '', endpoint: '', linkType: 'WEBHOOK', eventTypes: 'ALL', status: 'CONNECTED', remark: '' })
  dialog.value = true
}
function openEdit(row) {
  editing.value = true
  Object.assign(form, { id: row.id, name: row.name, endpoint: row.endpoint, linkType: row.link_type, eventTypes: row.event_types, status: row.status, remark: row.remark })
  dialog.value = true
}
async function save() {
  if (!form.name.trim()) return ElMessage.warning('请输入平台名称')
  if (editing.value) await api.updatePlatform(form.id, form)
  else await api.addPlatform(form)
  ElMessage.success('保存成功')
  dialog.value = false
  load()
}
async function test(row) {
  const res = await api.testPlatform(row.id)
  ElMessage.success(res.message || '测试推送成功')
  load()
}
async function toggle(row) {
  await api.togglePlatform(row.id)
  ElMessage.success(row.status === 'CONNECTED' ? '已断开' : '已连接')
  load()
}
async function remove(row) {
  await ElMessageBox.confirm(`确认删除联动平台「${row.name}」？`, '提示', { type: 'warning' })
  await api.deletePlatform(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
