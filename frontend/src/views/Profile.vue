<template>
  <div>
    <div class="page-head">
      <div>
        <h1>用户中心设置</h1>
        <p>个人资料维护、登录密码修改与当前会话信息</p>
      </div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><span class="card-title">个人资料</span><span class="card-sub">账号信息</span></div>
        <el-form :model="profile" label-width="96px">
          <el-form-item label="登录账号"><el-input :model-value="profile.username" disabled /></el-form-item>
          <el-form-item label="姓名"><el-input v-model="profile.nickname" /></el-form-item>
          <el-form-item label="所属角色"><el-input :model-value="profile.roleName" disabled /></el-form-item>
          <el-form-item label="所属组织"><el-input :model-value="profile.orgName || '集团总部'" disabled /></el-form-item>
          <el-form-item label="手机"><el-input v-model="profile.phone" /></el-form-item>
          <el-form-item label="邮箱"><el-input v-model="profile.email" /></el-form-item>
          <el-form-item><el-button type="primary" @click="saveProfile">保存资料</el-button></el-form-item>
        </el-form>
      </div>

      <div class="card">
        <div class="card-head"><span class="card-title">修改密码</span><span class="card-sub">符合安全策略要求</span></div>
        <el-form :model="pwd" label-width="96px">
          <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
          <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password placeholder="不少于 8 位，含大小写字母与数字" /></el-form-item>
          <el-form-item label="确认新密码"><el-input v-model="pwd.confirm" type="password" show-password /></el-form-item>
          <el-form-item><el-button type="primary" @click="changePwd">修改密码</el-button></el-form-item>
        </el-form>
        <div class="doc-box" style="margin-top:6px">密码策略：长度不少于 {{ policy.min_length || 8 }} 位；需包含大小写字母、数字与符号；连续失败 {{ policy.max_retry || 5 }} 次将锁定账号 {{ policy.lock_minutes || 15 }} 分钟；会话 {{ policy.session_timeout || 30 }} 分钟无操作自动退出。</div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><span class="card-title">当前登录信息</span><span class="card-sub">本次会话</span></div>
      <div class="kv">
        <span class="k">登录账号</span><span class="v">{{ profile.username }}</span>
        <span class="k">姓名</span><span class="v">{{ profile.nickname }}</span>
        <span class="k">角色</span><span class="v">{{ profile.roleName }}（{{ profile.roleCode }}）</span>
        <span class="k">数据范围</span><span class="v">{{ profile.roleCode === 'ADMIN' ? '全部数据' : '授权组织数据' }}</span>
        <span class="k">最近登录</span><span class="v">{{ profile.last_login_at || '当前会话' }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const profile = reactive({ username: '', nickname: '', roleName: '', roleCode: '', orgName: '', phone: '', email: '', last_login_at: '' })
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const policy = ref({})

onMounted(async () => {
  try {
    const me = await api.me()
    Object.assign(profile, {
      username: me.username, nickname: me.nickname || '', roleName: me.roleName || '',
      roleCode: me.roleCode || '', orgName: me.orgName || '集团总部',
      phone: me.phone || '', email: me.email || '', last_login_at: me.last_login_at || ''
    })
  } catch (e) {}
  try {
    const data = await api.userOverview()
    policy.value = data.policy || {}
  } catch (e) {}
})

async function saveProfile() {
  if (!profile.nickname.trim()) return ElMessage.warning('请输入姓名')
  await api.updateProfile({ nickname: profile.nickname, phone: profile.phone, email: profile.email })
  ElMessage.success('个人资料已保存')
  const stored = JSON.parse(localStorage.getItem('vp_user') || '{}')
  stored.nickname = profile.nickname
  localStorage.setItem('vp_user', JSON.stringify(stored))
}
async function changePwd() {
  if (!pwd.oldPassword || !pwd.newPassword) return ElMessage.warning('请填写原密码与新密码')
  if (pwd.newPassword.length < 8) return ElMessage.warning('新密码长度不得少于 8 位')
  if (pwd.newPassword !== pwd.confirm) return ElMessage.warning('两次输入的新密码不一致')
  await api.changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
  ElMessage.success('密码已修改，请重新登录')
  localStorage.removeItem('vp_token')
  localStorage.removeItem('vp_user')
  setTimeout(() => { location.hash = '#/login' }, 600)
}
</script>
