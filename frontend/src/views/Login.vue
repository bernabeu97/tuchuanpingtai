<template>
  <div class="login-wrap">
    <div class="login-left">
      <div class="brandline">
        <span class="mark">图</span>
        <span>VIDEO TRANSMISSION &amp; MANAGEMENT PLATFORM</span>
      </div>
      <div>
        <h1>统一接入 · 可靠传输<br />智能处理 · 安全可控</h1>
        <p>面向多路视频流统一接入、链路质量保障、录像存储、图像增强与智能告警的全流程闭环管理平台。原始视频证据全程只读留存，关键操作完整审计留痕。</p>
        <div class="chips">
          <span class="chip">多协议统一接入</span>
          <span class="chip">断链重连 · 边缘缓存</span>
          <span class="chip">主/子码流自适应</span>
          <span class="chip">9 类图像增强算法</span>
          <span class="chip">智能告警闭环</span>
          <span class="chip">导出审批与审计</span>
        </div>
      </div>
      <div style="font-size:12px;color:#7f95bd">© 2026 图传数据处理及软件管理平台 · 内部使用</div>
    </div>

    <div class="login-right">
      <div class="login-form">
        <h2>欢迎登录</h2>
        <div class="tip">请使用分配的账号登录平台</div>
        <el-form :model="form" @submit.prevent="onLogin">
          <el-form-item>
            <el-input v-model="form.username" placeholder="账号" size="large" :prefix-icon="User" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" type="password" placeholder="密码" size="large" show-password :prefix-icon="Lock" />
          </el-form-item>
          <el-form-item>
            <div style="display:flex;gap:10px;width:100%">
              <el-input v-model="form.captchaCode" placeholder="图形验证码" size="large" style="flex:1" @keyup.enter="onLogin" />
              <div class="captcha-box" @click="loadCaptcha" title="点击刷新验证码">{{ captchaText || '----' }}</div>
            </div>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" size="large" :loading="loading" @click="onLogin">登 录</el-button>
          </el-form-item>
        </el-form>
        <div class="login-foot">
          登录即表示同意遵守平台安全使用规范<br />
          连续登录失败将自动锁定账号，操作全程记录审计日志
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { api } from '../api'

const router = useRouter()
const loading = ref(false)
const captchaText = ref('')
const form = ref({ username: '', password: '', captchaKey: '', captchaCode: '' })

async function loadCaptcha() {
  try {
    const data = await api.captcha()
    form.value.captchaKey = data.captchaKey
    captchaText.value = data.captchaText
  } catch (e) {}
}

async function onLogin() {
  if (!form.value.username || !form.value.password) return ElMessage.warning('请输入账号和密码')
  if (!form.value.captchaCode) return ElMessage.warning('请输入验证码')
  loading.value = true
  try {
    const data = await api.login(form.value)
    localStorage.setItem('vp_token', data.token)
    localStorage.setItem('vp_user', JSON.stringify(data))
    ElMessage.success('登录成功')
    router.push('/dashboard')
  } catch (e) {
    loadCaptcha()
    form.value.captchaCode = ''
  } finally {
    loading.value = false
  }
}

onMounted(loadCaptcha)
</script>

<style scoped>
.captcha-box {
  width: 104px; height: 40px; border-radius: 6px; background: #eef4ff; border: 1px solid #dbe7fb;
  display: flex; align-items: center; justify-content: center; letter-spacing: 6px;
  font-family: Consolas, monospace; font-size: 19px; color: #1d4ed8; cursor: pointer; user-select: none;
}
</style>
