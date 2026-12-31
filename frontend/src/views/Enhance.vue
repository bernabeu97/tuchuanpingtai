<template>
  <div>
    <div class="page-head">
      <div>
        <h1>图像增强</h1>
        <p>低照度增强、降噪、对比度、细节、防抖、去雾等 9 种算法，仅作用于展示/分析副本</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openAddConfig"><el-icon><Plus /></el-icon>新增算法配置</el-button>
      </div>
    </div>

    <div class="alert-strip">
      <span class="ico">ℹ</span>
      <span><b>原始视频保全原则：</b>{{ principle }}。取证导出始终使用原始流，增强结果仅用于辅助查看与分析。</span>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">增强算法</div><div class="value">{{ algos.length }}<small>种</small></div><div class="hint">覆盖低照度/降噪/去雾/防抖等</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">已启用算法</div><div class="value" style="color:#059669">{{ enabledAlgos }}<small>种</small></div><div class="hint">当前全局启用</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">生效配置</div><div class="value">{{ configs.length }}<small>条</small></div><div class="hint">按点位/时段/场景</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">作用范围</div><div class="value" style="font-size:20px">展示副本</div><div class="hint">不改写原始证据</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">算法能力清单</span><span class="card-sub">点击开关启用/停用算法</span></div>
      <div class="grid-3">
        <div v-for="a in algos" :key="a.id" style="border:1px solid var(--border);border-radius:8px;padding:14px 16px">
          <div style="display:flex;justify-content:space-between;align-items:flex-start">
            <div>
              <div style="font-weight:600;font-size:13.5px">{{ a.name }}</div>
              <div class="mono muted" style="font-size:11px;margin-top:2px">{{ a.code }}</div>
            </div>
            <el-switch :model-value="a.enabled === 1" @change="(v) => toggle(a, v)" />
          </div>
          <div class="muted" style="font-size:12px;margin-top:8px;min-height:34px">{{ a.description }}</div>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-top:8px">
            <span class="pill-tag" :class="a.enabled === 1 ? 'green' : 'gray'"><span class="dot"></span>{{ a.enabled === 1 ? '已启用' : '未启用' }}</span>
            <span class="muted" style="font-size:11px">配置 {{ a.config_count }} 条</span>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">算法配置</span><span class="card-sub">按点位、时段、场景配置生效策略</span></div>
      <el-table :data="configs" size="small">
        <el-table-column prop="algo_name" label="算法" width="140" />
        <el-table-column prop="device_name" label="适用点位" min-width="140">
          <template #default="{ row }">{{ row.device_name || '全部点位' }}</template>
        </el-table-column>
        <el-table-column label="生效时段" width="120">
          <template #default="{ row }"><span class="pill-tag blue">{{ timeLabel(row.time_range) }}</span></template>
        </el-table-column>
        <el-table-column label="场景" width="110">
          <template #default="{ row }"><span class="pill-tag purple">{{ sceneLabel(row.scene) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <span class="pill-tag" :class="row.enabled === 1 ? 'green' : 'gray'"><span class="dot"></span>{{ row.enabled === 1 ? '生效中' : '已停用' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="作用副本" width="110"><template #default>展示/分析副本</template></el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="toggleConfig(row)">{{ row.enabled === 1 ? '停用' : '启用' }}</span>
            <span class="link-btn danger" @click="removeConfig(row)">删除</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="configDialog" title="新增算法配置" width="480px">
      <el-form :model="configForm" label-width="96px">
        <el-form-item label="算法">
          <el-select v-model="configForm.algoId" style="width:100%">
            <el-option v-for="a in algos" :key="a.id" :label="a.name" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="适用点位">
          <el-select v-model="configForm.deviceId" clearable placeholder="全部点位" style="width:100%">
            <el-option v-for="d in devices" :key="d.id" :label="`${d.code} · ${d.name}`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="生效时段">
          <el-select v-model="configForm.timeRange" style="width:100%">
            <el-option label="全天" value="ALL_DAY" /><el-option label="夜间" value="NIGHT" /><el-option label="白天" value="DAY" />
          </el-select>
        </el-form-item>
        <el-form-item label="场景">
          <el-select v-model="configForm.scene" style="width:100%">
            <el-option label="全部场景" value="ALL" /><el-option label="低照度" value="LOW_LIGHT" /><el-option label="雨雾" value="FOG" /><el-option label="强风抖动" value="WIND" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="configDialog = false">取消</el-button>
        <el-button type="primary" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const algos = ref([])
const configs = ref([])
const devices = ref([])
const principle = ref('')
const configDialog = ref(false)
const configForm = reactive({ algoId: 1, deviceId: null, timeRange: 'ALL_DAY', scene: 'ALL' })

const enabledAlgos = computed(() => algos.value.filter((a) => a.enabled === 1).length)
const timeLabel = (t) => ({ ALL_DAY: '全天', NIGHT: '夜间', DAY: '白天' }[t] || t)
const sceneLabel = (s) => ({ ALL: '全部场景', LOW_LIGHT: '低照度', FOG: '雨雾', WIND: '强风抖动' }[s] || s)

async function load() {
  const data = await api.enhanceAlgos()
  algos.value = data.algos || []
  configs.value = data.configs || []
  devices.value = data.devices || []
  principle.value = data.principle || ''
}
async function toggle(a, v) {
  await api.toggleAlgo(a.id, { enabled: v ? 1 : 0 })
  ElMessage.success(`算法「${a.name}」已${v ? '启用' : '停用'}`)
  load()
}
function openAddConfig() { configDialog.value = true }
async function saveConfig() {
  await api.addEnhanceConfig({ ...configForm })
  ElMessage.success('算法配置已保存')
  configDialog.value = false
  load()
}
async function toggleConfig(row) {
  await api.updateEnhanceConfig(row.id, { enabled: row.enabled === 1 ? 0 : 1 })
  ElMessage.success('配置已更新')
  load()
}
async function removeConfig(row) {
  await ElMessageBox.confirm('确认删除该算法配置？', '提示', { type: 'warning' })
  await api.deleteEnhanceConfig(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
