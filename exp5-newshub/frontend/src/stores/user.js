import { defineStore } from 'pinia'
import { authApi } from '@/api'
import { TOKEN_KEY, USER_KEY } from '@/api/http'

function readUser () {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: readUser(),
    initialized: false
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    isAdmin: (state) => state.user?.role === 'ADMIN',
    displayName: (state) => state.user?.nickname || state.user?.username || '访客'
  },
  actions: {
    setSession (data) {
      this.token = data.token
      this.user = data.user
      localStorage.setItem(TOKEN_KEY, data.token)
      localStorage.setItem(USER_KEY, JSON.stringify(data.user))
    },
    async login (payload) {
      const data = await authApi.login(payload)
      this.setSession(data)
      this.initialized = true
      return data
    },
    async register (payload) {
      const data = await authApi.register(payload)
      this.setSession(data)
      this.initialized = true
      return data
    },
    async fetchMe () {
      if (!this.token) {
        this.initialized = true
        return null
      }
      try {
        this.user = await authApi.me()
        localStorage.setItem(USER_KEY, JSON.stringify(this.user))
      } catch {
        this.clear()
      } finally {
        this.initialized = true
      }
      return this.user
    },
    async logout () {
      try {
        if (this.token) await authApi.logout()
      } catch {
        // 令牌已失效也继续清理本地状态
      }
      this.clear()
    },
    clear () {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }
})
