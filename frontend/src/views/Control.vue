<template>
  <div>
    <div class="page-head">
      <div>
        <h1>远程控制</h1>
        <p>云台方向控制、变焦调节、预置位设置与调用、设备参数配置与远程重启，操作全程留痕</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
      </div>
    </div>

    <div class="card">
      <div class="filter-bar">
        <el-select v-model="deviceId" filterable placeholder="选择控制点位" style="width:260px" @change="onDeviceChange">
          <el-option v-for="d in devices" :key="d.id" :label="`${d.code} · ${d.name}`" :value="d.id" />
        </el-select>
        <span class="pill-tag" :class="device ? (device.status === 'ONLINE' ? 'green' : (device.status === 'ALARM' ? 'orange' : 'red')) : 'gray'">
          <span class="dot"></span>{{ device ? statusText(device.status) : '未选择' }}
        </span>
        <span v-if="device" class="muted">协议 {{ device.protocol }} · 云台支持 {{ device.ptz_support === 1 ? '是' : '否' }}</span>
        <span class="grow"></span>
        <el-button size="small" @click="restart" :disabled="!device"><el-icon><RefreshRight /></el-icon>远程重启</el-button>
      </div>
    </div>

    <div class="grid-2-1" v-if="device">
      <div class="card">
        <div class="card-head"><span class="card-title">云台控制 · {{ device.name }}</span><span class="card-sub">八方向 + 变焦，指令实时下发</span></div>
        <div class="grid-2">
          <div>
            <div class="ptz-pad">
              <button @click="ptz('UP_LEFT')">↖</button>
              <button @click="ptz('UP')">↑</button>
              <button @click="ptz('UP_RIGHT')">↗</button>
              <button @click="ptz('LEFT')">←</button>
              <button class="center" @click="ptz('STOP')">■</button>
              <button @click="ptz('RIGHT')">→</button>
              <button @click="ptz('DOWN_LEFT')">↙</button>
              <button @click="ptz('DOWN')">↓</button>
              <button @click="ptz('DOWN_RIGHT')">↘</button>
            </div>
            <div style="margin-top:14px">
              <div class="card-sub" style="margin-bottom:6px">云台速度</div>
              <el-slider v-model="speed" :min="1" :max="10" show-stops :marks="{ 1: '1', 5: '5', 10: '10' }" />
            </div>
          </div>
          <div>
            <div class="card-sub" style="margin-bottom:6px">镜头变焦</div>
            <div style="display:flex;gap:8px;margin-bottom:14px">
              <el-button style="flex:1" @click="ptz('ZOOM_IN')">＋ 变焦放大</el-button>
              <el-button style="flex:1" @click="ptz('ZOOM_OUT')">－ 变焦缩小</el-button>
            </div>
            <div class="card-sub" style="margin-bottom:6px">光圈 / 聚焦</div>
            <div style="display:flex;gap:8px;margin-bottom:14px">
              <el-button style="flex:1" @click="ptz('FOCUS_NEAR')">聚焦近</el-button>
              <el-button style="flex:1" @click="ptz('FOCUS_FAR')">聚焦远</el-button>
            </div>
            <div class="card-sub" style="margin-bottom:6px">设备参数</div>
            <div class="kv">
              <span class="k">IP / 端口</span><span class="v mono">{{ device.ip }}:{{ device.port }}</span>
              <span class="k">主码流</span><span class="v mono">{{ device.stream_url }}</span>
              <span class="k">子码流</span><span class="v mono">{{ device.sub_stream_url }}</span>
            </div>
            <div style="display:flex;gap:8px;margin-top:12px">
              <el-button size="small" @click="saveParam">保存参数</el-button>
              <el-button size="small" @click="restart">远程重启</el-button>
            </div>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="card-head"><span class="card-title">预置位</span><span class="card-sub">点击调用 / 新增</span></div>
        <el-table :data="device.presets || []" size="small">
          <el-table-column prop="preset_no" label="编号" width="56" />
          <el-table-column prop="name" label="名称" />
          <el-table-column label="操作" width="90">
            <template #default="{ row }"><span class="link-btn" @click="callPreset(row)">调用</span></template>
          </el-table-column>
        </el-table>
        <div class="filter-bar" style="margin-top:12px">
          <el-input-number v-model="presetNo" :min="1" :max="255" size="small" style="width:100px" />
          <el-input v-model="presetName" size="small" placeholder="新预置位名称" style="width:130px" />
          <el-button size="small" type="primary" @click="addPreset">设置预置位</el-button>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">最近控制指令</span><span class="card-sub">指令下发记录（最新 10 条）</span></div>
      <el-table :data="device?.commands || []" size="small">
        <el-table-column prop="command" label="指令" width="140" />
        <el-table-column prop="param" label="参数" />
        <el-table-column prop="speed" label="速度" width="80" />
        <el-table-column prop="operator" label="操作人" width="100" />
        <el-table-column prop="created_at" label="下发时间" width="170" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const devices = ref([])
const deviceId = ref(null)
const device = ref(null)
const speed = ref(5)
const presetNo = ref(1)
const presetName = ref('')

const statusText = (s) => ({ ONLINE: '在线', OFFLINE: '离线', ALARM: '告警' }[s] || s)

async function load() {
  const data = await api.devices({ page: 1, size: 100 })
  devices.value = data.rows || []
  if (!deviceId.value && devices.value.length) deviceId.value = devices.value[0].id
  if (deviceId.value) await onDeviceChange(deviceId.value)
}
async function onDeviceChange(id) {
  device.value = await api.deviceDetail(id)
}
async function ptz(command) {
  if (!device.value) return
  await api.ptz(device.value.id, { command, param: command, speed: speed.value })
  ElMessage.success(`已下发云台指令：${command}`)
  onDeviceChange(device.value.id)
}
async function callPreset(row) {
  await api.callPreset(device.value.id, row.id)
  ElMessage.success(`已调用预置位「${row.name}」`)
  onDeviceChange(device.value.id)
}
async function addPreset() {
  if (!presetName.value.trim()) return ElMessage.warning('请输入预置位名称')
  await api.addPreset(device.value.id, { presetNo: presetNo.value, name: presetName.value.trim() })
  ElMessage.success('预置位已设置')
  presetName.value = ''
  onDeviceChange(device.value.id)
}
async function restart() {
  await ElMessageBox.confirm(`确认对「${device.value.name}」执行远程重启？`, '远程重启', { type: 'warning' })
  await api.restartDevice(device.value.id)
  ElMessage.success('重启指令已下发')
  onDeviceChange(device.value.id)
}
async function saveParam() {
  await api.updateDevice(device.value.id, {
    name: device.value.name, protocol: device.value.protocol, groupId: device.value.group_id,
    ip: device.value.ip, port: device.value.port, streamUrl: device.value.stream_url,
    subStreamUrl: device.value.sub_stream_url, manufacturer: device.value.manufacturer,
    model: device.value.model, ptzSupport: device.value.ptz_support, remark: device.value.remark
  })
  ElMessage.success('设备参数已保存')
}

onMounted(load)
</script>
