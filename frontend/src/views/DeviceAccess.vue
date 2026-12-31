<template>
  <div>
    <div class="page-head">
      <div>
        <h1>视频接入</h1>
        <p>多路视频流统一接入，兼容 RTSP、GB/T 28181、ONVIF 或甲方指定协议，屏蔽不同厂商设备的协议差异</p>
      </div>
      <div>
        <el-button @click="groupDialog = true">设备分组</el-button>
        <el-button type="primary" @click="openAdd"><el-icon><Plus /></el-icon>新增设备</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">接入设备总数</div><div class="value">{{ total }}<small>台</small></div><div class="hint">已纳管点位</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">在线设备</div><div class="value" style="color:#059669">{{ stats.onlineCount }}<small>台</small></div><div class="hint">在线率 {{ total ? ((stats.onlineCount * 100 / total).toFixed(1)) : 0 }}%</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">离线设备</div><div class="value" style="color:#dc2626">{{ stats.offlineCount }}<small>台</small></div><div class="hint">需排查链路或设备</div><div class="bar" style="background:#dc2626"></div></div>
      <div class="kpi-card"><div class="label">告警设备</div><div class="value" style="color:#d97706">{{ stats.alarmCount }}<small>台</small></div><div class="hint">异常状态待确认</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="设备名称 / 编码 / IP" style="width:220px" clearable @keyup.enter="load" />
        <el-select v-model="query.protocol" placeholder="协议" style="width:140px" @change="load">
          <el-option label="全部协议" value="ALL" />
          <el-option label="RTSP" value="RTSP" />
          <el-option label="GB/T 28181" value="GB28181" />
          <el-option label="ONVIF" value="ONVIF" />
          <el-option label="甲方指定协议" value="CUSTOM" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" style="width:120px" @change="load">
          <el-option label="全部状态" value="ALL" />
          <el-option label="在线" value="ONLINE" />
          <el-option label="离线" value="OFFLINE" />
          <el-option label="告警" value="ALARM" />
        </el-select>
        <el-select v-model="query.groupId" placeholder="分组" style="width:140px" clearable @change="load">
          <el-option v-for="g in groups" :key="g.id" :label="g.name" :value="g.id" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="grow"></span>
        <span class="muted">协议分布：</span>
        <span v-for="p in stats.protocolStats" :key="p.protocol" class="pill-tag blue">{{ p.protocol }} {{ p.count }}</span>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column prop="code" label="设备编码" width="100" />
        <el-table-column prop="name" label="设备名称" min-width="140" />
        <el-table-column prop="protocol" label="接入协议" width="104">
          <template #default="{ row }"><span class="pill-tag" :class="protocolClass(row.protocol)">{{ protocolLabel(row.protocol) }}</span></template>
        </el-table-column>
        <el-table-column prop="group_name" label="所属分组" width="110" />
        <el-table-column label="IP 地址" width="150">
          <template #default="{ row }"><span class="mono">{{ row.ip }}:{{ row.port }}</span></template>
        </el-table-column>
        <el-table-column prop="manufacturer" label="厂商" width="90" />
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.status === 'ONLINE' ? 'green' : (row.status === 'ALARM' ? 'orange' : 'red')"><span class="dot"></span>{{ statusText(row.status) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="在线率" width="82">
          <template #default="{ row }">{{ row.online_rate }}%</template>
        </el-table-column>
        <el-table-column label="码流" width="120">
          <template #default="{ row }"><span class="muted">{{ row.main_bitrate }}/{{ row.sub_bitrate }} kbps</span></template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="openDetail(row)">详情</span>
            <span class="link-btn" @click="openEdit(row)">编辑</span>
            <span class="link-btn" @click="testStream(row)">测试</span>
            <span class="link-btn danger" @click="remove(row)">删除</span>
          </template>
        </el-table-column>
      </el-table>
      <div style="display:flex;justify-content:flex-end;margin-top:12px">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="query.size" :current-page="query.page" @current-change="(p) => { query.page = p; load() }" />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="editing ? '编辑设备' : '新增设备'" width="620px">
      <el-form :model="form" label-width="96px">
        <div class="grid-2">
          <el-form-item label="设备编码"><el-input v-model="form.code" :disabled="editing" placeholder="CAM-025" /></el-form-item>
          <el-form-item label="设备名称"><el-input v-model="form.name" placeholder="请输入设备名称" /></el-form-item>
        </div>
        <div class="grid-2">
          <el-form-item label="接入协议">
            <el-select v-model="form.protocol" style="width:100%">
              <el-option label="RTSP" value="RTSP" /><el-option label="GB/T 28181" value="GB28181" />
              <el-option label="ONVIF" value="ONVIF" /><el-option label="甲方指定协议" value="CUSTOM" />
            </el-select>
          </el-form-item>
          <el-form-item label="所属分组">
            <el-select v-model="form.groupId" style="width:100%">
              <el-option v-for="g in groups" :key="g.id" :label="g.name" :value="g.id" />
            </el-select>
          </el-form-item>
        </div>
        <div class="grid-2">
          <el-form-item label="IP 地址"><el-input v-model="form.ip" placeholder="10.20.1.25" /></el-form-item>
          <el-form-item label="端口"><el-input-number v-model="form.port" :min="1" :max="65535" style="width:100%" /></el-form-item>
        </div>
        <div class="grid-2">
          <el-form-item label="厂商"><el-input v-model="form.manufacturer" placeholder="海康威视" /></el-form-item>
          <el-form-item label="型号"><el-input v-model="form.model" placeholder="DS-2CD3T46" /></el-form-item>
        </div>
        <el-form-item label="主码流地址"><el-input v-model="form.streamUrl" placeholder="rtsp://ip:554/Streaming/Channels/101" /></el-form-item>
        <el-form-item label="子码流地址"><el-input v-model="form.subStreamUrl" placeholder="rtsp://ip:554/Streaming/Channels/102" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="云台支持"><el-switch v-model="form.ptzSupport" :active-value="1" :inactive-value="0" /></el-form-item>
          <el-form-item label="状态">
            <el-select v-model="form.status" style="width:100%">
              <el-option label="在线" value="ONLINE" /><el-option label="离线" value="OFFLINE" /><el-option label="告警" value="ALARM" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="groupDialog" title="设备分组管理" width="560px">
      <div class="filter-bar">
        <el-input v-model="groupName" placeholder="新分组名称" style="width:220px" />
        <el-button type="primary" @click="addGroup">新增分组</el-button>
      </div>
      <el-table :data="groups" size="small">
        <el-table-column prop="name" label="分组名称" />
        <el-table-column prop="device_count" label="设备数" width="90" />
        <el-table-column prop="remark" label="说明" />
        <el-table-column label="操作" width="80">
          <template #default="{ row }"><span class="link-btn danger" @click="removeGroup(row)">删除</span></template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-drawer v-model="detailDrawer" title="设备详情" size="520px">
      <div v-if="detail" class="kv">
        <span class="k">设备编码</span><span class="v mono">{{ detail.code }}</span>
        <span class="k">设备名称</span><span class="v">{{ detail.name }}</span>
        <span class="k">接入协议</span><span class="v">{{ protocolLabel(detail.protocol) }}</span>
        <span class="k">所属分组</span><span class="v">{{ detail.group_name }}</span>
        <span class="k">IP / 端口</span><span class="v mono">{{ detail.ip }}:{{ detail.port }}</span>
        <span class="k">厂商 / 型号</span><span class="v">{{ detail.manufacturer }} / {{ detail.model }}</span>
        <span class="k">主码流</span><span class="v mono">{{ detail.stream_url }}</span>
        <span class="k">子码流</span><span class="v mono">{{ detail.sub_stream_url }}</span>
        <span class="k">状态</span><span class="v">{{ statusText(detail.status) }} · 在线率 {{ detail.online_rate }}%</span>
        <span class="k">最近心跳</span><span class="v">{{ detail.last_heartbeat }}</span>
        <span class="k">预置位</span><span class="v">{{ (detail.presets || []).map((p) => p.preset_no + ' ' + p.name).join('、') || '无' }}</span>
      </div>
      <div style="margin-top:16px">
        <div class="card-title" style="margin-bottom:8px">最近控制指令</div>
        <el-table :data="detail?.commands || []" size="small">
          <el-table-column prop="command" label="指令" width="120" />
          <el-table-column prop="param" label="参数" />
          <el-table-column prop="operator" label="操作人" width="80" />
          <el-table-column prop="created_at" label="时间" width="150" />
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const stats = ref({ protocolStats: [] })
const groups = ref([])
const query = reactive({ keyword: '', protocol: 'ALL', status: 'ALL', groupId: null, page: 1, size: 10 })
const dialog = ref(false)
const editing = ref(false)
const form = ref({})
const groupDialog = ref(false)
const groupName = ref('')
const detailDrawer = ref(false)
const detail = ref(null)

const statusText = (s) => ({ ONLINE: '在线', OFFLINE: '离线', ALARM: '告警' }[s] || s)
const protocolLabel = (p) => ({ RTSP: 'RTSP', GB28181: 'GB/T 28181', ONVIF: 'ONVIF', CUSTOM: '甲方协议' }[p] || p)
const protocolClass = (p) => ({ RTSP: 'blue', GB28181: 'purple', ONVIF: 'green', CUSTOM: 'orange' }[p] || 'gray')

async function load() {
  loading.value = true
  try {
    const data = await api.devices(query)
    rows.value = data.rows
    total.value = data.total
    stats.value = data
  } finally { loading.value = false }
}
async function loadGroups() { groups.value = await api.deviceGroups() }
function reset() { query.keyword = ''; query.protocol = 'ALL'; query.status = 'ALL'; query.groupId = null; query.page = 1; load() }

function openAdd() {
  editing.value = false
  form.value = { code: '', name: '', protocol: 'RTSP', groupId: 1, ip: '', port: 554, manufacturer: '海康威视', model: '', streamUrl: '', subStreamUrl: '', ptzSupport: 1, status: 'ONLINE', remark: '' }
  dialog.value = true
}
function openEdit(row) {
  editing.value = true
  form.value = { ...row, groupId: row.group_id, streamUrl: row.stream_url, subStreamUrl: row.sub_stream_url, ptzSupport: row.ptz_support }
  dialog.value = true
}
async function save() {
  if (!form.value.code || !form.value.name) return ElMessage.warning('请填写设备编码和名称')
  if (editing.value) await api.updateDevice(form.value.id, form.value)
  else await api.addDevice(form.value)
  ElMessage.success('保存成功')
  dialog.value = false
  load()
}
async function remove(row) {
  await ElMessageBox.confirm(`确认删除设备「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteDevice(row.id)
  ElMessage.success('已删除')
  load()
}
async function testStream(row) {
  const res = await api.stream(row.id, { streamType: 'MAIN', protocol: 'WEBRTC' })
  ElMessage.success(`流地址可用：${res.url}`)
  load()
}
async function openDetail(row) {
  detail.value = await api.deviceDetail(row.id)
  detailDrawer.value = true
}
async function addGroup() {
  if (!groupName.value.trim()) return ElMessage.warning('请输入分组名称')
  await api.addDeviceGroup({ name: groupName.value.trim() })
  groupName.value = ''
  ElMessage.success('分组已新增')
  loadGroups()
}
async function removeGroup(row) {
  await ElMessageBox.confirm(`确认删除分组「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteDeviceGroup(row.id)
  ElMessage.success('已删除')
  loadGroups()
}

onMounted(async () => { await loadGroups(); await load() })
</script>
