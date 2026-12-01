import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchMe, login as loginApi, register as registerApi } from '@/api/auth'

const TOKEN_KEY = 'laf.token'

/**
 * 登录态：token 同时存 Pinia 与 localStorage。
 *
 * localStorage 是为了刷新页面后还能恢复；每次刷新首次进入受保护路由时，
 * 路由守卫会调用 loadMe() 重新拉一次用户信息（角色和权限点以服务端为准）。
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref(null)
  const loading = ref(false)

  const isLoggedIn = computed(() => Boolean(token.value))
  const role = computed(() => user.value?.role || '')
  const permissions = computed(() => user.value?.permissions || [])
  const displayName = computed(() => user.value?.nickname || user.value?.studentNo || '未登录')

  const roleLabels = { STUDENT: '学生', ADMIN: '管理员', SUPER_ADMIN: '超级管理员' }
  const roleLabel = computed(() => roleLabels[role.value] || '')

  function setSession(payload) {
    token.value = payload.token
    user.value = payload.user || null
    localStorage.setItem(TOKEN_KEY, payload.token)
  }

  function clearSession() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
  }

  async function login(form) {
    loading.value = true
    try {
      const data = await loginApi(form)
      setSession(data)
      return data
    } finally {
      loading.value = false
    }
  }

  async function register(form) {
    loading.value = true
    try {
      return await registerApi(form)
    } finally {
      loading.value = false
    }
  }

  /** 有 token 但还没有用户信息时拉一次；失败说明 token 已失效，由调用方清理 */
  async function loadMe(force = false) {
    if (!token.value) return null
    if (user.value && !force) return user.value
    user.value = await fetchMe()
    return user.value
  }

  function logout() {
    clearSession()
  }

  function hasPermission(code) {
    return permissions.value.includes(code)
  }

  return {
    token,
    user,
    loading,
    isLoggedIn,
    role,
    roleLabel,
    permissions,
    displayName,
    login,
    register,
    loadMe,
    logout,
    clearSession,
    hasPermission
  }
})
