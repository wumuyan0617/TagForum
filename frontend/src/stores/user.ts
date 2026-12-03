import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import { clearToken, getToken, setToken } from '@/api/request'
import type { RegisterPayload, UserInfo } from '@/api/types'

/**
 * 用户会话 store（模块①）。
 * token 持久化在 localStorage；role 以 /users/me 返回为准，避免前端解 JWT。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(getToken())
  const user = ref<UserInfo | null>(null)
  let pending: Promise<UserInfo | null> | null = null

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => user.value?.role === 'ADMIN')
  const displayName = computed(() => user.value?.nickname || user.value?.username || '')

  /** 禁言是否仍在生效：muteUntil 为空表示永久 */
  const isMuted = computed(() => {
    const current = user.value
    if (!current || current.role === 'ADMIN' || !current.muted) return false
    if (!current.muteUntil) return true
    return new Date(current.muteUntil).getTime() > Date.now()
  })

  function applySession(nextToken: string, nextUser: UserInfo): void {
    token.value = nextToken
    user.value = nextUser
    setToken(nextToken)
  }

  function reset(): void {
    token.value = ''
    user.value = null
    clearToken()
  }

  async function loginAction(username: string, password: string): Promise<UserInfo> {
    const result = await authApi.login({ username, password })
    applySession(result.token, result.user)
    return result.user
  }

  async function registerAction(payload: RegisterPayload): Promise<UserInfo> {
    await authApi.register(payload)
    // 注册接口只返回用户信息，这里复用登录拿 token，保证注册后直接进入登录态
    return loginAction(payload.username, payload.password)
  }

  /** 刷新页面后恢复用户信息；失败即认为会话失效 */
  async function ensureLoaded(): Promise<UserInfo | null> {
    if (!token.value) return null
    if (user.value) return user.value
    if (pending) return pending
    pending = (async () => {
      try {
        const me = await authApi.getMe()
        user.value = me
        return me
      } catch {
        reset()
        return null
      } finally {
        pending = null
      }
    })()
    return pending
  }

  async function refreshMe(): Promise<UserInfo> {
    const me = await authApi.getMe()
    user.value = me
    return me
  }

  async function updateProfile(payload: { nickname?: string }): Promise<UserInfo> {
    const me = await authApi.updateMe(payload)
    user.value = me
    return me
  }

  async function changePassword(oldPassword: string, newPassword: string): Promise<UserInfo> {
    const me = await authApi.updateMe({ oldPassword, newPassword })
    user.value = me
    return me
  }

  async function logoutAction(): Promise<void> {
    try {
      if (token.value) await authApi.logout()
    } catch {
      /* 退出失败不阻塞本地清理 */
    } finally {
      reset()
    }
  }

  return {
    token,
    user,
    isLoggedIn,
    isAdmin,
    isMuted,
    displayName,
    loginAction,
    registerAction,
    ensureLoaded,
    refreshMe,
    updateProfile,
    changePassword,
    logoutAction,
    reset,
  }
})
