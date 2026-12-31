import { createRouter, createWebHashHistory } from 'vue-router'
import Layout from './layout/Layout.vue'

const routes = [
  { path: '/login', name: 'login', component: () => import('./views/Login.vue'), meta: { title: '登录' } },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('./views/Dashboard.vue'), meta: { title: '工作台首页', group: '工作台' } },
      { path: 'device/access', name: 'deviceAccess', component: () => import('./views/DeviceAccess.vue'), meta: { title: '视频接入', group: '核心业务管理' } },
      { path: 'device/transmit', name: 'deviceTransmit', component: () => import('./views/Transmit.vue'), meta: { title: '实时传输', group: '核心业务管理' } },
      { path: 'device/link', name: 'deviceLink', component: () => import('./views/Link.vue'), meta: { title: '链路保障', group: '核心业务管理' } },
      { path: 'security', name: 'security', component: () => import('./views/Security.vue'), meta: { title: '安全机制', group: '核心业务管理' } },
      { path: 'device/control', name: 'deviceControl', component: () => import('./views/Control.vue'), meta: { title: '远程控制', group: '核心业务管理' } },
      { path: 'linkage', name: 'linkage', component: () => import('./views/Linkage.vue'), meta: { title: '平台联动', group: '核心业务管理' } },
      { path: 'extend', name: 'extend', component: () => import('./views/Extend.vue'), meta: { title: '扩展能力', group: '核心业务管理' } },
      { path: 'preview', name: 'preview', component: () => import('./views/Preview.vue'), meta: { title: '实时视频预览', group: '实时视频与数据管理' } },
      { path: 'record', name: 'record', component: () => import('./views/Record.vue'), meta: { title: '录像管理', group: '实时视频与数据管理' } },
      { path: 'enhance', name: 'enhance', component: () => import('./views/Enhance.vue'), meta: { title: '图像增强', group: '实时视频与数据管理' } },
      { path: 'alert', name: 'alert', component: () => import('./views/Alert.vue'), meta: { title: '智能告警', group: '实时视频与数据管理' } },
      { path: 'data', name: 'data', component: () => import('./views/Data.vue'), meta: { title: '数据管理', group: '实时视频与数据管理' } },
      { path: 'ops', name: 'ops', component: () => import('./views/Ops.vue'), meta: { title: '系统运维', group: '实时视频与数据管理' } },
      { path: 'openapi', name: 'openapi', component: () => import('./views/OpenApi.vue'), meta: { title: '接口服务', group: '实时视频与数据管理' } },
      { path: 'user', name: 'user', component: () => import('./views/User.vue'), meta: { title: '用户权限管理', group: '用户管理' } },
      { path: 'profile', name: 'profile', component: () => import('./views/Profile.vue'), meta: { title: '用户中心设置', group: '用户管理' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({ history: createWebHashHistory(), routes })

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('vp_token')
  if (to.path !== '/login' && !token) return next('/login')
  if (to.path === '/login' && token) return next('/dashboard')
  next()
})

export default router
