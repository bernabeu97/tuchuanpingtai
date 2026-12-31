import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/', timeout: 30000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('vp_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code !== 200) {
        ElMessage.error(body.msg || '请求失败')
        return Promise.reject(new Error(body.msg || '请求失败'))
      }
      return body.data
    }
    return body
  },
  (err) => {
    const status = err.response?.status
    const msg = err.response?.data?.msg || err.message || '网络异常'
    if (status === 401) {
      localStorage.removeItem('vp_token')
      if (!location.hash.startsWith('#/login')) location.hash = '#/login'
    }
    ElMessage.error(msg)
    return Promise.reject(err)
  }
)

export const api = {
  login: (data) => http.post('/api/auth/login', data),
  logout: () => http.post('/api/auth/logout'),
  me: () => http.get('/api/auth/me'),
  updateProfile: (data) => http.put('/api/auth/profile', data),
  changePassword: (data) => http.post('/api/auth/password', data),
  captcha: () => http.get('/api/auth/captcha'),

  dashboardOverview: () => http.get('/api/dashboard/overview'),
  dashboardDeviceStatus: () => http.get('/api/dashboard/device-status'),
  dashboardAlertTrend: () => http.get('/api/dashboard/alert-trend'),
  dashboardBandwidth: () => http.get('/api/dashboard/bandwidth'),
  dashboardAlertTypes: () => http.get('/api/dashboard/alert-types'),
  dashboardNotices: () => http.get('/api/dashboard/notices'),
  dashboardQuick: () => http.get('/api/dashboard/quick-stats'),

  deviceGroups: () => http.get('/api/device/groups'),
  addDeviceGroup: (data) => http.post('/api/device/groups', data),
  deleteDeviceGroup: (id) => http.delete(`/api/device/groups/${id}`),
  devices: (params) => http.get('/api/device/list', { params }),
  deviceDetail: (id) => http.get(`/api/device/${id}`),
  addDevice: (data) => http.post('/api/device', data),
  updateDevice: (id, data) => http.put(`/api/device/${id}`, data),
  deleteDevice: (id) => http.delete(`/api/device/${id}`),
  restartDevice: (id) => http.post(`/api/device/${id}/restart`),
  ptz: (id, data) => http.post(`/api/device/${id}/ptz`, data),
  addPreset: (id, data) => http.post(`/api/device/${id}/presets`, data),
  callPreset: (id, presetId) => http.post(`/api/device/${id}/presets/${presetId}/call`),
  stream: (id, data) => http.post(`/api/device/${id}/stream`, data),
  snapshot: (id, data) => http.post(`/api/device/${id}/snapshot`, data || {}),
  heartbeat: (id) => http.post(`/api/device/${id}/heartbeat`),

  linkOverview: () => http.get('/api/link/overview'),
  linkDevice: (id) => http.get(`/api/link/device/${id}`),
  linkReconnect: (id) => http.post(`/api/link/reconnect/${id}`),
  linkStats: () => http.get('/api/link/stats'),

  securityOverview: () => http.get('/api/security/overview'),
  securityPolicy: (data) => http.put('/api/security/policy', data),
  createApproval: (data) => http.post('/api/security/approval', data),
  approve: (id, data) => http.post(`/api/security/approval/${id}/approve`, data || {}),
  reject: (id, data) => http.post(`/api/security/approval/${id}/reject`, data || {}),

  recordPlans: () => http.get('/api/record/plans'),
  addRecordPlan: (data) => http.post('/api/record/plans', data),
  updateRecordPlan: (id, data) => http.put(`/api/record/plans/${id}`, data),
  deleteRecordPlan: (id) => http.delete(`/api/record/plans/${id}`),
  recordings: (params) => http.get('/api/record/list', { params }),
  exportRecord: (data) => http.post('/api/record/export', data),

  enhanceAlgos: () => http.get('/api/enhance/algos'),
  toggleAlgo: (id, data) => http.post(`/api/enhance/algos/${id}/toggle`, data || {}),
  addEnhanceConfig: (data) => http.post('/api/enhance/configs', data),
  updateEnhanceConfig: (id, data) => http.put(`/api/enhance/configs/${id}`, data),
  deleteEnhanceConfig: (id) => http.delete(`/api/enhance/configs/${id}`),

  alertRules: () => http.get('/api/alert/rules'),
  addAlertRule: (data) => http.post('/api/alert/rules', data),
  updateAlertRule: (id, data) => http.put(`/api/alert/rules/${id}`, data),
  deleteAlertRule: (id) => http.delete(`/api/alert/rules/${id}`),
  alertEvents: (params) => http.get('/api/alert/events', { params }),
  alertEventDetail: (id) => http.get(`/api/alert/events/${id}`),
  disposeAlert: (id, data) => http.post(`/api/alert/events/${id}/dispose`, data),
  pushAlert: (id) => http.post(`/api/alert/events/${id}/push`),
  alertStats: () => http.get('/api/alert/stats'),

  linkageOverview: () => http.get('/api/linkage/overview'),
  addPlatform: (data) => http.post('/api/linkage/platforms', data),
  updatePlatform: (id, data) => http.put(`/api/linkage/platforms/${id}`, data),
  deletePlatform: (id) => http.delete(`/api/linkage/platforms/${id}`),
  testPlatform: (id) => http.post(`/api/linkage/platforms/${id}/test`),
  togglePlatform: (id) => http.post(`/api/linkage/platforms/${id}/toggle`),

  extendOverview: () => http.get('/api/extend/overview'),
  addExtendGroup: (data) => http.post('/api/extend/groups', data),
  addStorage: (data) => http.post('/api/extend/storage', data),
  updateStorage: (id, data) => http.put(`/api/extend/storage/${id}`, data),

  dataOverview: () => http.get('/api/data/overview'),
  addTag: (data) => http.post('/api/data/tags', data),
  deleteTag: (id) => http.delete(`/api/data/tags/${id}`),
  archiveEvent: (data) => http.post('/api/data/archive', data),
  backup: (data) => http.post('/api/data/backup', data || {}),
  dataExport: (data) => http.post('/api/data/export', data),

  opsOverview: () => http.get('/api/ops/overview'),
  opsLogs: (params) => http.get('/api/ops/logs', { params }),
  saveConfig: (data) => http.post('/api/ops/configs', data),
  restartService: (id) => http.post(`/api/ops/service/${id}/restart`),

  userOverview: () => http.get('/api/user/overview'),
  addOrg: (data) => http.post('/api/user/orgs', data),
  updateOrg: (id, data) => http.put(`/api/user/orgs/${id}`, data),
  deleteOrg: (id) => http.delete(`/api/user/orgs/${id}`),
  addRole: (data) => http.post('/api/user/roles', data),
  updateRole: (id, data) => http.put(`/api/user/roles/${id}`, data),
  deleteRole: (id) => http.delete(`/api/user/roles/${id}`),
  assignMenus: (id, data) => http.post(`/api/user/roles/${id}/menus`, data),
  assignOrgs: (id, data) => http.post(`/api/user/roles/${id}/orgs`, data),
  addUser: (data) => http.post('/api/user/users', data),
  updateUser: (id, data) => http.put(`/api/user/users/${id}`, data),
  resetPwd: (id, data) => http.post(`/api/user/users/${id}/reset-password`, data),
  deleteUser: (id) => http.delete(`/api/user/users/${id}`),
  userPolicy: (data) => http.put('/api/user/policy', data),

  openClients: () => http.get('/api/open/clients'),
  addClient: (data) => http.post('/api/open/clients', data),
  toggleClient: (id) => http.put(`/api/open/clients/${id}/toggle`),
  deleteClient: (id) => http.delete(`/api/open/clients/${id}`),
  openStream: (params) => http.get('/api/open/stream', { params }),
  openAlerts: (params) => http.get('/api/open/alerts', { params }),
  openDevices: (params) => http.get('/api/open/devices', { params }),
  openUsers: (params) => http.get('/api/open/users', { params })
}

export default http
