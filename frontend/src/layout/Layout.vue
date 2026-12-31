<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="brand">
        <div class="logo">
          <div class="mark">图</div>
          <div>
            <div class="name">图传数据处理及<br />软件管理平台</div>
            <div class="sub">VIDEO TRANSMISSION PLATFORM</div>
          </div>
        </div>
      </div>
      <div class="menu-wrap">
        <template v-for="g in menuGroups" :key="g.title">
          <div class="group-title">{{ g.title }}</div>
          <div
            v-for="m in g.items"
            :key="m.path"
            class="item"
            :class="{ active: route.path === m.path }"
            @click="go(m.path)"
          >
            <span class="dot"></span>{{ m.title }}
          </div>
        </template>
      </div>
      <div class="foot">v1.0.0 · 安全合规 · 全程留痕</div>
    </aside>

    <div class="main">
      <div class="topbar">
        <div class="crumb">{{ route.meta.group || '工作台' }} / <b>{{ route.meta.title }}</b></div>
        <div class="spacer"></div>
        <span class="pill"><span class="dot-live"></span>系统运行状态正常</span>
        <span v-if="pendingAlerts > 0" class="pill warn" @click="go('/alert')" style="cursor:pointer">
          <el-icon><Bell /></el-icon>待处置告警 {{ pendingAlerts }}
        </span>
        <el-popover placement="bottom-end" :width="330" trigger="click">
          <template #reference>
            <span class="pill" style="background:#eff6ff;color:#1d4ed8;cursor:pointer">
              <el-icon><Message /></el-icon>通知 {{ notices.length }}
            </span>
          </template>
          <div style="max-height:300px;overflow:auto">
            <div v-for="n in notices" :key="n.id" style="padding:8px 4px;border-bottom:1px solid #f1f5f9">
              <div style="font-size:12.5px;font-weight:500">{{ n.title }}</div>
              <div style="font-size:11.5px;color:#8a94a6;margin-top:2px">{{ n.content }}</div>
            </div>
            <div v-if="!notices.length" style="color:#8a94a6;padding:10px">暂无通知</div>
          </div>
        </el-popover>
        <el-dropdown @command="onCommand">
          <span class="user">
            <span class="avatar">{{ (user.nickname || 'A').slice(0, 1) }}</span>
            <span>{{ user.nickname || '管理员' }} · {{ user.roleName || roleLabel }}</span>
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">用户中心设置</el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
      <div class="content">
        <router-view :key="route.fullPath" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const router = useRouter()
const user = ref(JSON.parse(localStorage.getItem('vp_user') || '{}'))
const pendingAlerts = ref(0)
const notices = ref([])

const groups = [
  { title: '工作台', items: [{ title: '工作台首页', path: '/dashboard' }] },
  {
    title: '核心业务管理',
    items: [
      { title: '视频接入', path: '/device/access' },
      { title: '实时传输', path: '/device/transmit' },
      { title: '链路保障', path: '/device/link' },
      { title: '安全机制', path: '/security' },
      { title: '远程控制', path: '/device/control' },
      { title: '平台联动', path: '/linkage' },
      { title: '扩展能力', path: '/extend' }
    ]
  },
  {
    title: '实时视频与数据管理',
    items: [
      { title: '实时视频预览', path: '/preview' },
      { title: '录像管理', path: '/record' },
      { title: '图像增强', path: '/enhance' },
      { title: '智能告警', path: '/alert' },
      { title: '数据管理', path: '/data' },
      { title: '系统运维', path: '/ops' },
      { title: '接口服务', path: '/openapi' }
    ]
  },
  {
    title: '用户管理',
    items: [
      { title: '用户权限管理', path: '/user' },
      { title: '用户中心设置', path: '/profile' }
    ]
  }
]

const menuGroups = computed(() => {
  const allowed = user.value.menus
  if (!allowed || !Array.isArray(allowed)) return groups
  const names = new Set()
  const walk = (list) => (list || []).forEach((m) => { names.add(m.name); walk(m.children) })
  walk(allowed)
  if (!names.size) return groups
  return groups
    .map((g) => ({ ...g, items: g.items.filter((i) => names.has(i.title)) }))
    .filter((g) => g.items.length > 0)
})

const roleLabel = computed(() => {
  const map = { ADMIN: '超级管理员', OPS: '运维管理员', AUDITOR: '安全审计员', VIEWER: '只读用户' }
  return map[user.value.roleCode] || user.value.roleCode || ''
})

function go(path) {
  router.push(path)
}

async function onCommand(cmd) {
  if (cmd === 'logout') {
    try { await api.logout() } catch (e) {}
    localStorage.removeItem('vp_token')
    localStorage.removeItem('vp_user')
    router.push('/login')
  } else if (cmd === 'profile') {
    router.push('/profile')
  }
}

onMounted(async () => {
  try {
    const ov = await api.dashboardOverview()
    pendingAlerts.value = ov.pendingAlerts || 0
    notices.value = await api.dashboardNotices()
  } catch (e) {}
})
</script>
