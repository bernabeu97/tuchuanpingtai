<template>
  <div>
    <div class="page-head">
      <div>
        <h1>数据管理</h1>
        <p>录像、抓拍、告警事件统一归档，支持数据标签、备份与导出审批</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button @click="backupDialog = true"><el-icon><FolderOpened /></el-icon>数据备份</el-button>
        <el-button type="primary" @click="exportDialog = true"><el-icon><Download /></el-icon>申请导出</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">录像数据</div><div class="value">{{ data.recordCount || 0 }}<small>条</small></div><div class="hint">可回放录像文件</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">抓拍数据</div><div class="value">{{ data.snapshotCount || 0 }}<small>张</small></div><div class="hint">取证抓拍原图</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">归档事件</div><div class="value">{{ data.archiveCount || 0 }}<small>条</small></div><div class="hint">已归档可追溯</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">数据标签</div><div class="value">{{ tags.length }}<small>个</small></div><div class="hint">用于分类检索</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">数据标签</span><span class="card-sub">新增 / 删除标签</span></div>
        <div class="filter-bar">
          <el-input v-model="tagName" placeholder="标签名称" style="width:170px" />
          <el-color-picker v-model="tagColor" />
          <el-button type="primary" @click="addTag">新增标签</el-button>
        </div>
        <div style="display:flex;flex-wrap:wrap;gap:8px;margin-top:6px">
          <span v-for="t in tags" :key="t.id" class="pill-tag" :style="{ background: t.color + '18', color: t.color }">
            {{ t.name }} · {{ t.ref_count }}
            <span style="cursor:pointer;margin-left:2px" @click="removeTag(t)">×</span>
          </span>
        </div>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">存储节点</span><span class="card-sub">归档与备份存储位置</span></div>
        <el-table :data="data.storage || []" size="small">
          <el-table-column prop="name" label="节点" />
          <el-table-column label="类型" width="90"><template #default="{ row }">{{ row.node_type === 'CENTER' ? '中心存储' : '边缘缓存' }}</template></el-table-column>
          <el-table-column label="使用率" width="160">
            <template #default="{ row }"><el-progress :percentage="Math.min(100, Math.round(row.used_tb * 100 / (row.total_tb || 1)))" :stroke-width="7" /></template>
          </el-table-column>
          <el-table-column label="状态" width="80">
            <template #default="{ row }"><span class="pill-tag" :class="row.status === 'ONLINE' ? 'green' : 'orange'">{{ row.status === 'ONLINE' ? '在线' : '告警' }}</span></template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">事件归档</span><span class="card-sub">告警事件关联录像、截图与标签归档</span></div>
      <el-table :data="data.archives || []" size="small">
        <el-table-column prop="archive_no" label="归档编号" width="150"><template #default="{ row }"><span class="mono">{{ row.archive_no }}</span></template></el-table-column>
        <el-table-column prop="title" label="归档标题" min-width="160" />
        <el-table-column prop="device_name" label="关联点位" width="130" />
        <el-table-column label="标签" min-width="160">
          <template #default="{ row }">
            <span v-for="t in String(row.tags || '').split(',').filter(Boolean)" :key="t" class="pill-tag gray" style="margin-right:4px">{{ t }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="storage_path" label="存储路径" min-width="200"><template #default="{ row }"><span class="mono">{{ row.storage_path }}</span></template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }"><span class="pill-tag green">已归档</span></template></el-table-column>
        <el-table-column prop="archived_by" label="归档人" width="86" />
        <el-table-column prop="archived_at" label="归档时间" width="150" />
      </el-table>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">备份记录</span><span class="card-sub">配置与数据备份</span></div>
        <el-table :data="data.backups || []" size="small">
          <el-table-column prop="name" label="备份名称" min-width="170" />
          <el-table-column label="类型" width="80"><template #default="{ row }"><span class="pill-tag blue">{{ row.backup_type === 'CONFIG' ? '配置' : '数据' }}</span></template></el-table-column>
          <el-table-column label="大小" width="86"><template #default="{ row }">{{ (row.size_kb / 1024).toFixed(1) }} MB</template></el-table-column>
          <el-table-column label="状态" width="80"><template #default="{ row }"><span class="pill-tag" :class="row.status === 'SUCCESS' ? 'green' : 'red'">{{ row.status === 'SUCCESS' ? '成功' : '失败' }}</span></template></el-table-column>
          <el-table-column prop="created_at" label="时间" width="150" />
        </el-table>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">导出申请记录</span><span class="card-sub">需审批后导出</span></div>
        <el-table :data="data.exports || []" size="small">
          <el-table-column prop="title" label="申请标题" min-width="170" />
          <el-table-column prop="applicant" label="申请人" width="86" />
          <el-table-column label="状态" width="86">
            <template #default="{ row }"><span class="pill-tag" :class="row.status === 'APPROVED' ? 'green' : (row.status === 'REJECTED' ? 'red' : 'orange')">{{ row.status === 'APPROVED' ? '已通过' : (row.status === 'REJECTED' ? '已驳回' : '待审批') }}</span></template>
          </el-table-column>
          <el-table-column prop="created_at" label="申请时间" width="150" />
        </el-table>
      </div>
    </div>

    <el-dialog v-model="backupDialog" title="数据备份" width="420px">
      <el-form label-width="90px">
        <el-form-item label="备份类型">
          <el-select v-model="backupType" style="width:100%">
            <el-option label="配置备份" value="CONFIG" /><el-option label="数据备份" value="DATA" />
          </el-select>
        </el-form-item>
        <div class="muted" style="font-size:12px">备份文件将保存在 /data/video-platform/backup/ 目录下</div>
      </el-form>
      <template #footer>
        <el-button @click="backupDialog = false">取消</el-button>
        <el-button type="primary" @click="doBackup">开始备份</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="exportDialog" title="申请数据导出" width="500px">
      <el-form :model="exportForm" label-width="90px">
        <el-form-item label="申请标题"><el-input v-model="exportForm.title" placeholder="如：近 7 日告警数据导出" /></el-form-item>
        <el-form-item label="导出类型">
          <el-select v-model="exportForm.exportType" style="width:100%">
            <el-option label="录像" value="RECORD" /><el-option label="抓拍" value="SNAPSHOT" /><el-option label="告警数据" value="DATA" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请原因"><el-input v-model="exportForm.reason" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="导出范围"><el-input v-model="exportForm.scope" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="exportDialog = false">取消</el-button>
        <el-button type="primary" @click="doExport">提交审批</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const data = ref({})
const tags = computed(() => data.value.tags || [])
const tagName = ref('')
const tagColor = ref('#2563EB')
const backupDialog = ref(false)
const backupType = ref('CONFIG')
const exportDialog = ref(false)
const exportForm = reactive({ title: '', exportType: 'DATA', reason: '', scope: '按筛选条件导出' })

async function load() {
  data.value = await api.dataOverview()
}
async function addTag() {
  if (!tagName.value.trim()) return ElMessage.warning('请输入标签名称')
  await api.addTag({ name: tagName.value.trim(), color: tagColor.value })
  ElMessage.success('标签已新增')
  tagName.value = ''
  load()
}
async function removeTag(t) {
  await ElMessageBox.confirm(`确认删除标签「${t.name}」？`, '提示', { type: 'warning' })
  await api.deleteTag(t.id)
  ElMessage.success('已删除')
  load()
}
async function doBackup() {
  const res = await api.backup({ backupType: backupType.value })
  ElMessage.success(`备份完成：${res.name}`)
  backupDialog.value = false
  load()
}
async function doExport() {
  if (!exportForm.title.trim()) return ElMessage.warning('请填写申请标题')
  await api.dataExport({ ...exportForm })
  ElMessage.success('导出申请已提交审批')
  exportDialog.value = false
  load()
}

onMounted(load)
</script>
