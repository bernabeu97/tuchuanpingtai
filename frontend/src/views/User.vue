<template>
  <div>
    <div class="page-head">
      <div>
        <h1>用户权限管理</h1>
        <p>组织架构、角色与用户管理，菜单权限 + 数据权限双重控制，登录策略与导出审批统一配置</p>
      </div>
      <div>
        <el-button @click="load">刷新</el-button>
        <el-button @click="openAddUser"><el-icon><Plus /></el-icon>新增账号</el-button>
        <el-button type="primary" @click="openAddRole"><el-icon><Plus /></el-icon>新增角色</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="label">组织架构</div><div class="value">{{ orgs.length }}<small>个</small></div><div class="hint">支持多级组织</div><div class="bar"></div></div>
      <div class="kpi-card"><div class="label">角色</div><div class="value">{{ roles.length }}<small>个</small></div><div class="hint">菜单 + 数据权限</div><div class="bar" style="background:#2563eb"></div></div>
      <div class="kpi-card"><div class="label">用户账号</div><div class="value">{{ users.length }}<small>个</small></div><div class="hint">启用 {{ enabledUsers }} 个</div><div class="bar" style="background:#10b981"></div></div>
      <div class="kpi-card"><div class="label">待审批导出</div><div class="value" style="color:#d97706">{{ pendingApprovals }}<small>单</small></div><div class="hint">导出审批流程</div><div class="bar" style="background:#f59e0b"></div></div>
    </div>

    <div class="grid-2-1">
      <div class="card">
        <div class="card-head"><span class="card-title">用户账号</span><span class="card-sub">按组织 / 角色分配账号</span></div>
        <div class="filter-bar">
          <el-input v-model="userKeyword" placeholder="账号 / 姓名" style="width:180px" clearable />
          <el-select v-model="roleFilter" placeholder="全部角色" clearable style="width:140px">
            <el-option v-for="r in roles" :key="r.id" :label="r.name" :value="r.id" />
          </el-select>
        </div>
        <el-table :data="filteredUsers" size="small">
          <el-table-column prop="username" label="账号" width="110" />
          <el-table-column prop="nickname" label="姓名" width="100" />
          <el-table-column prop="org_name" label="所属组织" width="120" />
          <el-table-column label="角色" width="110">
            <template #default="{ row }"><span class="pill-tag" :class="roleClass(row.role_code)">{{ row.role_name }}</span></template>
          </el-table-column>
          <el-table-column prop="phone" label="手机" width="120" />
          <el-table-column prop="last_login_at" label="最近登录" width="150" />
          <el-table-column label="状态" width="80">
            <template #default="{ row }"><span class="pill-tag" :class="row.status === 1 ? 'green' : 'gray'"><span class="dot"></span>{{ row.status === 1 ? '启用' : '停用' }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <span class="link-btn" @click="openEditUser(row)">编辑</span>
              <span class="link-btn" @click="resetPwd(row)">重置密码</span>
              <span class="link-btn" @click="toggleUser(row)">{{ row.status === 1 ? '停用' : '启用' }}</span>
              <span class="link-btn danger" v-if="row.username !== 'admin'" @click="removeUser(row)">删除</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="card">
        <div class="card-head"><span class="card-title">组织架构</span><span class="card-sub">新增子组织</span></div>
        <div class="filter-bar">
          <el-input v-model="orgName" placeholder="新组织名称" style="width:130px" />
          <el-select v-model="orgParent" style="width:110px">
            <el-option label="顶级组织" :value="0" />
            <el-option v-for="o in orgs" :key="o.id" :label="o.name" :value="o.id" />
          </el-select>
          <el-button type="primary" size="small" @click="addOrg">新增</el-button>
        </div>
        <div class="org-tree">
          <div v-for="o in orgTree" :key="o.id">
            <div class="node" :class="{ active: activeOrg === o.id }" @click="activeOrg = o.id">
              <span style="font-weight:600">{{ o.name }}</span>
              <span class="muted" style="font-size:11px">{{ o.code }}</span>
              <span class="grow" style="flex:1"></span>
              <span class="muted" style="font-size:11px">{{ o.user_count }} 人</span>
            </div>
            <div class="child">
              <div v-for="c in o.children" :key="c.id" class="node">
                <span>{{ c.name }}</span>
                <span class="muted" style="font-size:11px">{{ c.code }}</span>
                <span class="grow" style="flex:1"></span>
                <span class="muted" style="font-size:11px">{{ c.user_count }} 人</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">角色权限配置</span><span class="card-sub">菜单权限矩阵 + 数据范围</span></div>
      <el-table :data="roles" size="small">
        <el-table-column prop="name" label="角色名称" width="140" />
        <el-table-column prop="code" label="角色编码" width="110" />
        <el-table-column label="数据范围" width="120">
          <template #default="{ row }"><span class="pill-tag blue">{{ scopeText(row.data_scope) }}</span></template>
        </el-table-column>
        <el-table-column prop="user_count" label="用户数" width="80" />
        <el-table-column prop="remark" label="说明" min-width="180" />
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <span class="link-btn" @click="openPerm(row)">菜单权限</span>
            <span class="link-btn" @click="openDataScope(row)">数据权限</span>
            <span class="link-btn" @click="openEditRole(row)">编辑</span>
            <span class="link-btn danger" @click="removeRole(row)">删除</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">登录策略</span><span class="card-sub">与安全机制联动</span></div>
        <el-form :model="policyForm" label-width="120px" size="small">
          <el-form-item label="密码最小长度"><el-input-number v-model="policyForm.minLength" :min="6" :max="20" /></el-form-item>
          <el-form-item label="最大失败次数"><el-input-number v-model="policyForm.maxRetry" :min="3" :max="10" /></el-form-item>
          <el-form-item label="锁定时长(分钟)"><el-input-number v-model="policyForm.lockMinutes" :min="5" :max="60" /></el-form-item>
          <el-form-item label="会话超时(分钟)"><el-input-number v-model="policyForm.sessionTimeout" :min="5" :max="120" /></el-form-item>
          <el-form-item><el-button type="primary" @click="savePolicy">保存策略</el-button></el-form-item>
        </el-form>
      </div>
      <div class="card">
        <div class="card-head"><span class="card-title">导出审批单</span><span class="card-sub">最新 20 条</span></div>
        <el-table :data="approvals" size="small" max-height="260">
          <el-table-column prop="title" label="申请标题" min-width="170" show-overflow-tooltip />
          <el-table-column prop="applicant" label="申请人" width="86" />
          <el-table-column label="状态" width="86">
            <template #default="{ row }"><span class="pill-tag" :class="row.status === 'APPROVED' ? 'green' : (row.status === 'REJECTED' ? 'red' : 'orange')">{{ row.status === 'APPROVED' ? '已通过' : (row.status === 'REJECTED' ? '已驳回' : '待审批') }}</span></template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 新增/编辑账号 -->
    <el-dialog v-model="userDialog" :title="userEditing ? '编辑账号' : '新增账号'" width="520px">
      <el-form :model="userForm" label-width="90px">
        <div class="grid-2">
          <el-form-item label="账号"><el-input v-model="userForm.username" :disabled="userEditing" placeholder="登录账号" /></el-form-item>
          <el-form-item label="姓名"><el-input v-model="userForm.nickname" /></el-form-item>
        </div>
        <div class="grid-2">
          <el-form-item label="所属组织">
            <el-select v-model="userForm.orgId" style="width:100%"><el-option v-for="o in orgs" :key="o.id" :label="o.name" :value="o.id" /></el-select>
          </el-form-item>
          <el-form-item label="角色">
            <el-select v-model="userForm.roleId" style="width:100%"><el-option v-for="r in roles" :key="r.id" :label="r.name" :value="r.id" /></el-select>
          </el-form-item>
        </div>
        <div class="grid-2">
          <el-form-item label="手机"><el-input v-model="userForm.phone" /></el-form-item>
          <el-form-item label="邮箱"><el-input v-model="userForm.email" /></el-form-item>
        </div>
        <el-form-item v-if="!userEditing" label="初始密码"><el-input v-model="userForm.password" type="password" show-password placeholder="不少于 8 位，含大小写字母与数字" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="userDialog = false">取消</el-button>
        <el-button type="primary" @click="saveUser">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增/编辑角色 -->
    <el-dialog v-model="roleDialog" :title="roleEditing ? '编辑角色' : '新增角色'" width="480px">
      <el-form :model="roleForm" label-width="90px">
        <el-form-item label="角色名称"><el-input v-model="roleForm.name" /></el-form-item>
        <el-form-item label="角色编码"><el-input v-model="roleForm.code" :disabled="roleEditing" placeholder="如 OPS2" /></el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="roleForm.dataScope" style="width:100%">
            <el-option label="全部数据" value="ALL" /><el-option label="本组织数据" value="ORG" /><el-option label="自定义范围" value="CUSTOM" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明"><el-input v-model="roleForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" @click="saveRole">保存</el-button>
      </template>
    </el-dialog>

    <!-- 菜单权限 -->
    <el-dialog v-model="permDialog" :title="`菜单权限 · ${permRole?.name || ''}`" width="720px">
      <div class="filter-bar">
        <el-button size="small" @click="checkAll(true)">全选</el-button>
        <el-button size="small" @click="checkAll(false)">清空</el-button>
        <span class="muted">已选 {{ permChecked.length }} 个菜单</span>
      </div>
      <el-checkbox-group v-model="permChecked" style="display:grid;grid-template-columns:repeat(3,1fr);gap:6px">
        <el-checkbox v-for="m in menus" :key="m.id" :value="m.id" :label="m.id">
          <span :style="{ fontWeight: m.menu_type === 'M' ? 600 : 400 }">{{ m.name }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="permDialog = false">取消</el-button>
        <el-button type="primary" @click="savePerm">保存菜单权限</el-button>
      </template>
    </el-dialog>

    <!-- 数据权限 -->
    <el-dialog v-model="scopeDialog" :title="`数据权限 · ${scopeRole?.name || ''}`" width="520px">
      <div class="muted" style="margin-bottom:10px">选择该角色可访问的组织数据范围</div>
      <el-checkbox-group v-model="scopeChecked" style="display:grid;grid-template-columns:1fr 1fr;gap:6px">
        <el-checkbox v-for="o in orgs" :key="o.id" :value="o.id" :label="o.id">{{ o.name }}</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="scopeDialog = false">取消</el-button>
        <el-button type="primary" @click="saveScope">保存数据权限</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const orgs = ref([])
const roles = ref([])
const users = ref([])
const menus = ref([])
const roleMenus = ref([])
const roleOrgs = ref([])
const approvals = ref([])
const policyForm = reactive({ minLength: 8, requireComplex: 1, maxRetry: 5, lockMinutes: 15, sessionTimeout: 30, auditRetentionDays: 180 })
const userKeyword = ref('')
const roleFilter = ref(null)
const activeOrg = ref(1)
const orgName = ref('')
const orgParent = ref(0)

const userDialog = ref(false)
const userEditing = ref(false)
const userForm = reactive({ username: '', nickname: '', orgId: 1, roleId: 2, phone: '', email: '', password: '' })
const roleDialog = ref(false)
const roleEditing = ref(false)
const roleForm = reactive({ name: '', code: '', dataScope: 'ORG', remark: '' })
const permDialog = ref(false)
const permRole = ref(null)
const permChecked = ref([])
const scopeDialog = ref(false)
const scopeRole = ref(null)
const scopeChecked = ref([])

const enabledUsers = computed(() => users.value.filter((u) => u.status === 1).length)
const pendingApprovals = computed(() => approvals.value.filter((a) => a.status === 'PENDING').length)
const orgTree = computed(() => orgs.value.filter((o) => o.parent_id === 0).map((o) => ({ ...o, children: orgs.value.filter((c) => c.parent_id === o.id) })))
const filteredUsers = computed(() => users.value.filter((u) => {
  const kw = userKeyword.value.trim()
  if (kw && !(`${u.username}${u.nickname}`.includes(kw))) return false
  if (roleFilter.value && u.role_id !== roleFilter.value) return false
  return true
}))

const scopeText = (s) => ({ ALL: '全部数据', ORG: '本组织数据', CUSTOM: '自定义范围' }[s] || s)
const roleClass = (c) => ({ ADMIN: 'purple', OPS: 'blue', AUDITOR: 'orange', VIEWER: 'gray' }[c] || 'gray')

async function load() {
  const data = await api.userOverview()
  orgs.value = data.orgs || []
  roles.value = data.roles || []
  users.value = data.users || []
  menus.value = data.menus || []
  roleMenus.value = data.roleMenus || []
  roleOrgs.value = data.roleOrgs || []
  approvals.value = data.approvals || []
  const p = data.policy || {}
  Object.assign(policyForm, { minLength: p.min_length, requireComplex: p.require_complex, maxRetry: p.max_retry, lockMinutes: p.lock_minutes, sessionTimeout: p.session_timeout, auditRetentionDays: p.audit_retention_days })
}

function openAddUser() {
  userEditing.value = false
  resetUserForm()
  userDialog.value = true
}
function openAddRole() {
  roleEditing.value = false
  Object.assign(roleForm, { id: null, name: '', code: '', dataScope: 'ORG', remark: '' })
  roleDialog.value = true
}
function openEditUser(row) {
  userEditing.value = true
  Object.assign(userForm, { id: row.id, username: row.username, nickname: row.nickname, orgId: row.org_id, roleId: row.role_id, phone: row.phone, email: row.email, password: '' })
  userDialog.value = true
}
function resetUserForm() {
  Object.assign(userForm, { id: null, username: '', nickname: '', orgId: 1, roleId: 2, phone: '', email: '', password: '' })
}
async function saveUser() {
  if (!userEditing.value && (!userForm.username.trim() || !userForm.password)) return ElMessage.warning('请填写账号和初始密码')
  if (userEditing.value) await api.updateUser(userForm.id, userForm)
  else await api.addUser(userForm)
  ElMessage.success('保存成功')
  userDialog.value = false
  load()
}
async function resetPwd(row) {
  const { value } = await ElMessageBox.prompt(`为账号「${row.username}」设置新密码（不少于 8 位）`, '重置密码', { inputType: 'password', confirmButtonText: '确认重置', cancelButtonText: '取消' })
  if (!value || value.length < 8) return ElMessage.warning('密码长度不得少于 8 位')
  await api.resetPwd(row.id, { password: value })
  ElMessage.success('密码已重置')
}
async function toggleUser(row) {
  await api.updateUser(row.id, { ...row, orgId: row.org_id, roleId: row.role_id, status: row.status === 1 ? 0 : 1 })
  ElMessage.success(row.status === 1 ? '已停用' : '已启用')
  load()
}
async function removeUser(row) {
  await ElMessageBox.confirm(`确认删除账号「${row.username}」？`, '提示', { type: 'warning' })
  await api.deleteUser(row.id)
  ElMessage.success('已删除')
  load()
}
async function addOrg() {
  if (!orgName.value.trim()) return ElMessage.warning('请输入组织名称')
  await api.addOrg({ name: orgName.value.trim(), parentId: orgParent.value })
  orgName.value = ''
  ElMessage.success('组织已新增')
  load()
}

function openEditRole(row) {
  roleEditing.value = true
  Object.assign(roleForm, { id: row.id, name: row.name, code: row.code, dataScope: row.data_scope, remark: row.remark })
  roleDialog.value = true
}
async function saveRole() {
  if (!roleForm.name.trim() || !roleForm.code.trim()) return ElMessage.warning('请填写角色名称和编码')
  if (roleEditing.value) await api.updateRole(roleForm.id, roleForm)
  else await api.addRole(roleForm)
  ElMessage.success('保存成功')
  roleDialog.value = false
  load()
}
async function removeRole(row) {
  await ElMessageBox.confirm(`确认删除角色「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteRole(row.id)
  ElMessage.success('已删除')
  load()
}
function openPerm(row) {
  permRole.value = row
  permChecked.value = roleMenus.value.filter((rm) => rm.role_id === row.id).map((rm) => rm.menu_id)
  permDialog.value = true
}
function checkAll(v) { permChecked.value = v ? menus.value.map((m) => m.id) : [] }
async function savePerm() {
  await api.assignMenus(permRole.value.id, { menuIds: permChecked.value })
  ElMessage.success('菜单权限已保存')
  permDialog.value = false
  load()
}
function openDataScope(row) {
  scopeRole.value = row
  scopeChecked.value = roleOrgs.value.filter((ro) => ro.role_id === row.id).map((ro) => ro.org_id)
  scopeDialog.value = true
}
async function saveScope() {
  await api.assignOrgs(scopeRole.value.id, { orgIds: scopeChecked.value })
  ElMessage.success('数据权限已保存')
  scopeDialog.value = false
  load()
}
async function savePolicy() {
  await api.userPolicy({ ...policyForm })
  ElMessage.success('登录策略已保存')
  load()
}

onMounted(async () => { resetUserForm(); await load() })
</script>
