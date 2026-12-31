<template>
  <div>
    <div class="page-head">
      <div>
        <h1>实时视频预览</h1>
        <p>1 / 4 / 9 / 16 分屏实时预览，支持主/子码流切换、抓拍取证与云台控制</p>
      </div>
      <div>
        <el-button @click="openPicker">添加点位</el-button>
        <el-button type="primary" @click="loadDevices"><el-icon><Refresh /></el-icon>刷新点位</el-button>
      </div>
    </div>

    <div class="card" style="padding:12px 16px">
      <div class="filter-bar" style="margin-bottom:0">
        <div class="chip-tabs">
          <span class="chip-tab" v-for="n in [1, 4, 9, 16]" :key="n" :class="{ active: grid === n }" @click="setGrid(n)">{{ n }} 分屏</span>
        </div>
        <span class="grow"></span>
        <el-select v-model="streamType" size="small" style="width:110px" @change="reloadStreams">
          <el-option label="主码流" value="MAIN" /><el-option label="子码流" value="SUB" />
        </el-select>
        <el-select v-model="protocol" size="small" style="width:120px" @change="reloadStreams">
          <el-option label="WEBRTC" value="WEBRTC" /><el-option label="HLS" value="HLS" /><el-option label="HTTP-FLV" value="HTTP-FLV" /><el-option label="RTSP" value="RTSP" />
        </el-select>
        <span class="pill-tag green"><span class="dot"></span>实时预览中 {{ activeCount }} 路</span>
      </div>
    </div>

    <div class="card" style="padding:12px">
      <div :style="gridStyle">
        <div v-for="(tile, idx) in tiles" :key="idx" class="video-tile" :class="{ selected: selectedIdx === idx }" @click="selectedIdx = idx">
          <template v-if="tile">
            <div style="position:absolute;inset:0;background:linear-gradient(135deg,#0b1220 0%,#132038 55%,#1b2f52 100%)"></div>
            <div style="position:absolute;inset:0;display:flex;align-items:center;justify-content:center;flex-direction:column;color:#94a3b8;font-size:12px;gap:6px">
              <el-icon :size="26" color="#334155"><VideoCamera /></el-icon>
              <span class="mono" style="color:#64748b;font-size:11px">{{ tile.code }} · {{ tile.streamType }} 码流</span>
              <span style="color:#475569;font-size:11px">{{ tile.url }}</span>
            </div>
            <div class="corner">{{ tile.name }}</div>
            <div class="corner-r">{{ tile.code }}</div>
            <div class="live"><span class="d"></span>LIVE · {{ protocol }}</div>
          </template>
          <template v-else>
            <div class="placeholder">
              <span class="ico">▣</span>
              <div>空闲窗口</div>
              <div style="font-size:11px;color:#475569">点击「添加点位」选择监控通道</div>
            </div>
          </template>
        </div>
      </div>
    </div>

    <div class="grid-2-1" v-if="current">
      <div class="card">
        <div class="card-head">
          <span class="card-title">{{ current.name }} · 控制面板</span>
          <span class="card-sub">{{ current.code }} · {{ current.protocol }} · {{ current.status }}</span>
        </div>
        <div class="grid-2">
          <div>
            <div class="ptz-pad">
              <button @click="ptz('UP_LEFT')">↖</button><button @click="ptz('UP')">↑</button><button @click="ptz('UP_RIGHT')">↗</button>
              <button @click="ptz('LEFT')">←</button><button class="center" @click="ptz('STOP')">■</button><button @click="ptz('RIGHT')">→</button>
              <button @click="ptz('DOWN_LEFT')">↙</button><button @click="ptz('DOWN')">↓</button><button @click="ptz('DOWN_RIGHT')">↘</button>
            </div>
            <div style="display:flex;gap:8px;margin-top:10px">
              <el-button style="flex:1" size="small" @click="ptz('ZOOM_IN')">＋ 变焦</el-button>
              <el-button style="flex:1" size="small" @click="ptz('ZOOM_OUT')">－ 变焦</el-button>
            </div>
            <el-slider v-model="speed" :min="1" :max="10" style="margin-top:14px" />
          </div>
          <div>
            <div class="card-sub" style="margin-bottom:6px">预置位调用</div>
            <div style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:14px">
              <el-button v-for="p in current.presets || []" :key="p.id" size="small" @click="callPreset(p)">{{ p.preset_no }} {{ p.name }}</el-button>
              <span v-if="!(current.presets || []).length" class="muted">该点位暂无预置位</span>
            </div>
            <div class="card-sub" style="margin-bottom:6px">操作</div>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <el-button type="primary" size="small" @click="snapshot"><el-icon><Camera /></el-icon>抓拍取证</el-button>
              <el-button size="small" @click="switchStream">切换{{ streamType === 'MAIN' ? '子码流' : '主码流' }}</el-button>
              <el-button size="small" @click="restart">远程重启</el-button>
              <el-button size="small" @click="goControl">前往远程控制</el-button>
            </div>
            <div class="kv" style="margin-top:14px">
              <span class="k">设备地址</span><span class="v mono">{{ current.ip }}:{{ current.port }}</span>
              <span class="k">主码流</span><span class="v mono">{{ current.stream_url }}</span>
              <span class="k">子码流</span><span class="v mono">{{ current.sub_stream_url }}</span>
              <span class="k">最近心跳</span><span class="v">{{ current.last_heartbeat }}</span>
            </div>
          </div>
        </div>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">本次会话抓拍</span><span class="card-sub">共 {{ snapshots.length }} 张</span></div>
        <div v-for="s in snapshots.slice(0, 6)" :key="s.id" style="display:flex;justify-content:space-between;padding:7px 0;border-bottom:1px solid #f1f5f9;font-size:12px">
          <span class="mono">{{ s.fileName }}</span>
          <span class="muted">{{ s.time }}</span>
        </div>
        <div v-if="!snapshots.length" class="muted" style="padding:8px 0">尚未抓拍，点击「抓拍取证」保存当前画面为原始取证材料</div>
      </div>
    </div>

    <el-dialog v-model="pickerDialog" title="选择预览点位" width="640px">
      <el-input v-model="keyword" placeholder="搜索点位名称 / 编码" style="margin-bottom:10px" clearable />
      <el-table :data="filteredDevices" size="small" max-height="360" @row-click="addTile">
        <el-table-column prop="code" label="编码" width="96" />
        <el-table-column prop="name" label="点位名称" />
        <el-table-column prop="protocol" label="协议" width="90" />
        <el-table-column label="状态" width="86">
          <template #default="{ row }"><span class="pill-tag" :class="row.status === 'ONLINE' ? 'green' : (row.status === 'ALARM' ? 'orange' : 'red')">{{ statusText(row.status) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ row }"><span class="link-btn" @click.stop="addTile(row)">添加</span></template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()
const devices = ref([])
const tiles = ref([])
const grid = ref(4)
const selectedIdx = ref(0)
const streamType = ref('SUB')
const protocol = ref('WEBRTC')
const speed = ref(5)
const pickerDialog = ref(false)
const keyword = ref('')
const snapshots = ref([])
const currentDetail = ref(null)

const gridStyle = computed(() => ({
  display: 'grid',
  gap: '10px',
  gridTemplateColumns: `repeat(${grid.value === 1 ? 1 : (grid.value === 4 ? 2 : 4)}, minmax(0,1fr))`
}))
const activeCount = computed(() => tiles.value.filter(Boolean).length)
const current = computed(() => currentDetail.value)
const filteredDevices = computed(() => {
  const kw = keyword.value.trim()
  return devices.value.filter((d) => !kw || `${d.name}${d.code}`.includes(kw))
})
const statusText = (s) => ({ ONLINE: '在线', OFFLINE: '离线', ALARM: '告警' }[s] || s)

async function loadDevices() {
  const data = await api.devices({ page: 1, size: 100 })
  devices.value = data.rows || []
  if (!tiles.value.length) {
    tiles.value = new Array(grid.value).fill(null)
    const online = devices.value.filter((d) => d.status !== 'OFFLINE').slice(0, 4)
    online.forEach((d, i) => { tiles.value[i] = { ...d, streamType: streamType.value, url: streamType.value === 'MAIN' ? d.stream_url : d.sub_stream_url } })
    if (online.length) selectTile(0)
  }
}
function setGrid(n) {
  grid.value = n
  const next = tiles.value.slice(0, n)
  while (next.length < n) next.push(null)
  tiles.value = next
  if (selectedIdx.value >= n) selectedIdx.value = 0
  if (tiles.value[0]) selectTile(0)
}
function openPicker() { keyword.value = ''; pickerDialog.value = true }
async function addTile(row) {
  let idx = tiles.value.findIndex((t) => !t)
  if (idx === -1) {
    if (tiles.value.length < 16) {
      const nextGrid = grid.value === 1 ? 4 : (grid.value === 4 ? 9 : 16)
      setGrid(nextGrid)
      idx = tiles.value.findIndex((t) => !t)
    } else { idx = selectedIdx.value }
  }
  tiles.value[idx] = { ...row, streamType: streamType.value, url: streamType.value === 'MAIN' ? row.stream_url : row.sub_stream_url }
  pickerDialog.value = false
  selectedIdx.value = idx
  await selectTile(idx)
  try { await api.stream(row.id, { streamType: streamType.value, protocol: protocol.value }) } catch (e) {}
  ElMessage.success(`已添加点位「${row.name}」到窗口 ${idx + 1}`)
}
async function selectTile(idx) {
  const tile = tiles.value[idx]
  if (!tile) { currentDetail.value = null; return }
  try { currentDetail.value = await api.deviceDetail(tile.id) } catch (e) { currentDetail.value = null }
}
function reloadStreams() {
  tiles.value = tiles.value.map((t) => t ? { ...t, streamType: streamType.value, url: streamType.value === 'MAIN' ? t.stream_url : t.sub_stream_url } : t)
  ElMessage.success('码流切换已生效')
}
async function ptz(command) {
  if (!current.value) return
  await api.ptz(current.value.id, { command, param: command, speed: speed.value })
  ElMessage.success(`已下发指令：${command}`)
}
async function callPreset(p) {
  await api.callPreset(current.value.id, p.id)
  ElMessage.success(`已调用预置位「${p.name}」`)
}
async function snapshot() {
  if (!current.value) return
  const res = await api.snapshot(current.value.id, {})
  snapshots.value.unshift({ id: res.snapshotId, fileName: res.fileName, time: new Date().toLocaleTimeString('zh-CN', { hour12: false }) })
  ElMessage.success(res.message || '抓拍成功')
}
async function switchStream() {
  streamType.value = streamType.value === 'MAIN' ? 'SUB' : 'MAIN'
  reloadStreams()
}
async function restart() {
  await ElMessageBox.confirm(`确认远程重启「${current.value.name}」？`, '远程重启', { type: 'warning' })
  await api.restartDevice(current.value.id)
  ElMessage.success('重启指令已下发')
}
function goControl() { router.push('/device/control') }

onMounted(loadDevices)
</script>

<style scoped>
.video-tile { cursor: pointer; transition: border-color .15s; }
.video-tile.selected { border-color: #3b82f6; box-shadow: 0 0 0 1px #3b82f6 inset; }
</style>
