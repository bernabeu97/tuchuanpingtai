<template>
  <div>
    <div class="page-head">
      <div>
        <h1>扩展能力</h1>
        <p>点位分组扩容、存储节点扩容、协议扩展与角色模板，支撑平台规模持续增长</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="storageDialog = true"><el-icon><Plus /></el-icon>扩容存储节点</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">点位分组</div><div class="value">{{ groups.length }}<small>个</small></div><div class="hint">支持新增分组与扩容</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">存储总容量</div><div class="value">{{ storageTotal.total || 0 }}<small>TB</small></div><div class="hint">已用 {{ storageTotal.used || 0 }} TB</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">存储节点</div><div class="value">{{ storage.length }}<small>个</small></div><div class="hint">中心 + 边缘节点</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">接入协议种类</div><div class="value">{{ protocolStats.length }}<small>类</small></div><div class="hint">RTSP / GB28181 / ONVIF / 甲方协议</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">点位分组管理</span><span class="card-sub">新增分组、按分组纳管点位</span></div>
        <div class="filter-bar">
          <el-input v-model="groupName" placeholder="新分组名称" style="width:220px" />
          <el-button type="primary" @click="addGroup">新增分组</el-button>
        </div>
        <el-table :data="groups" size="small">
          <el-table-column prop="name" label="分组名称" />
          <el-table-column prop="device_count" label="设备数" width="90" />
          <el-table-column prop="remark" label="说明" />
        </el-table>
      </div>

      <div class="card">
        <div class="card-head"><span class="card-title">协议扩展与接入能力</span><span class="card-sub">按协议统计接入设备</span></div>
        <div ref="protoRef" style="height:230px"></div>
        <div class="kv" style="margin-top:10px">
          <span class="k">已支持协议</span><span class="v">RTSP / GB/T 28181 / ONVIF / 甲方指定协议</span>
          <span class="k">扩展方式</span><span class="v">协议适配网关插件化接入，新协议按插件规范扩展</span>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">存储节点扩容</span><span class="card-sub">中心存储与边缘缓存</span></div>
      <el-table :data="storage" size="small">
        <el-table-column prop="name" label="节点名称" min-width="150" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }"><span class="pill-tag" :class="row.node_type === 'CENTER' ? 'blue' : 'purple'">{{ row.node_type === 'CENTER' ? '中心存储' : '边缘缓存' }}</span></template>
        </el-table-column>
        <el-table-column label="容量使用" width="200">
          <template #default="{ row }">
            <el-progress :percentage="Math.min(100, Math.round(row.used_tb * 100 / (row.total_tb || 1)))" :stroke-width="8" :color="row.used_tb / row.total_tb > 0.85 ? '#dc2626' : '#2563eb'" />
          </template>
        </el-table-column>
        <el-table-column label="已用 / 总量" width="130">
          <template #default="{ row }">{{ row.used_tb }} / {{ row.total_tb }} TB</template>
        </el-table-column>
        <el-table-column prop="path" label="存储路径" min-width="200">
          <template #default="{ row }"><span class="mono">{{ row.path }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.status === 'ONLINE' ? 'green' : 'orange'"><span class="dot"></span>{{ row.status === 'ONLINE' ? '在线' : '告警' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }"><span class="link-btn" @click="openEditStorage(row)">扩容</span></template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">扩展模板</span><span class="card-sub">可复用的扩展配置模板</span></div>
      <div class="grid-3">
        <div v-for="t in templates" :key="t.id" style="border:1px solid var(--border);border-radius:8px;padding:14px 16px">
          <div style="font-weight:600;margin-bottom:6px">{{ t.cfg_value }}</div>
          <div class="muted" style="font-size:12px">{{ t.remark }}</div>
          <div class="mono muted" style="margin-top:8px">{{ t.cfg_key }}</div>
        </div>
      </div>
    </div>

    <el-dialog v-model="storageDialog" title="扩容存储节点" width="500px">
      <el-form :model="storageForm" label-width="96px">
        <el-form-item label="节点名称"><el-input v-model="storageForm.name" placeholder="如：边缘缓存节点-南区" /></el-form-item>
        <el-form-item label="节点类型">
          <el-select v-model="storageForm.nodeType" style="width:100%">
            <el-option label="中心存储" value="CENTER" /><el-option label="边缘缓存" value="EDGE" />
          </el-select>
        </el-form-item>
        <el-form-item label="总容量(TB)"><el-input-number v-model="storageForm.totalTb" :min="1" :max="10000" style="width:100%" /></el-form-item>
        <el-form-item label="存储路径"><el-input v-model="storageForm.path" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="storageDialog = false">取消</el-button>
        <el-button type="primary" @click="addStorage">确认扩容</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editStorageDialog" title="调整存储节点容量" width="500px">
      <el-form :model="editStorageForm" label-width="96px">
        <el-form-item label="节点名称"><el-input v-model="editStorageForm.name" /></el-form-item>
        <el-form-item label="总容量(TB)"><el-input-number v-model="editStorageForm.totalTb" :min="1" :max="10000" style="width:100%" /></el-form-item>
        <el-form-item label="已用容量(TB)"><el-input-number v-model="editStorageForm.usedTb" :min="0" :max="10000" :precision="1" style="width:100%" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editStorageForm.status" style="width:100%">
            <el-option label="在线" value="ONLINE" /><el-option label="告警" value="WARN" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editStorageDialog = false">取消</el-button>
        <el-button type="primary" @click="updateStorage">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const groups = ref([])
const storage = ref([])
const roles = ref([])
const protocolStats = ref([])
const storageTotal = ref({})
const templates = ref([])
const groupName = ref('')
const protoRef = ref(null)
let protoChart = null
const storageDialog = ref(false)
const storageForm = reactive({ name: '', nodeType: 'EDGE', totalTb: 32, usedTb: 0, status: 'ONLINE', path: '/data/video-platform/storage/' })
const editStorageDialog = ref(false)
const editStorageForm = reactive({ id: null, name: '', totalTb: 0, usedTb: 0, status: 'ONLINE' })

async function load() {
  const data = await api.extendOverview()
  groups.value = data.groups || []
  storage.value = data.storage || []
  roles.value = data.roles || []
  protocolStats.value = data.protocolStats || []
  storageTotal.value = data.storageTotal || {}
  templates.value = data.templates || []
  await nextTick()
  renderProto()
}
function renderProto() {
  if (!protoRef.value) return
  if (!protoChart) protoChart = echarts.init(protoRef.value)
  const colors = { GB28181: '#6d28d9', ONVIF: '#10b981', RTSP: '#2563eb', CUSTOM: '#f59e0b' }
  protoChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { fontSize: 11, color: '#64748b' } },
    series: [{
      type: 'pie', radius: ['44%', '68%'], center: ['50%', '44%'],
      label: { formatter: '{b}\n{c} 台', fontSize: 11, color: '#475569' },
      data: protocolStats.value.map((p) => ({ name: p.name, value: p.value, itemStyle: { color: colors[p.name] || '#94a3b8' } }))
    }]
  })
}
async function addGroup() {
  if (!groupName.value.trim()) return ElMessage.warning('请输入分组名称')
  await api.addExtendGroup({ name: groupName.value.trim() })
  groupName.value = ''
  ElMessage.success('分组已新增')
  load()
}
async function addStorage() {
  if (!storageForm.name.trim()) return ElMessage.warning('请输入节点名称')
  await api.addStorage({ ...storageForm })
  ElMessage.success('存储节点已扩容')
  storageDialog.value = false
  storageForm.name = ''
  load()
}
function openEditStorage(row) {
  Object.assign(editStorageForm, { id: row.id, name: row.name, totalTb: row.total_tb, usedTb: row.used_tb, status: row.status })
  editStorageDialog.value = true
}
async function updateStorage() {
  await api.updateStorage(editStorageForm.id, editStorageForm)
  ElMessage.success('存储节点已更新')
  editStorageDialog.value = false
  load()
}

onMounted(load)
</script>
