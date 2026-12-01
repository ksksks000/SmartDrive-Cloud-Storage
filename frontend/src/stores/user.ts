import { defineStore } from 'pinia'

interface UserInfo {
  userId: number
  username: string
  nickname: string
  tenantId: number
  tenantName: string
  admin: boolean
}

export const useUserStore = defineStore('user', {
  state: () => ({
    accessToken: localStorage.getItem('access_token') || '',
    refreshToken: localStorage.getItem('refresh_token') || '',
    userInfo: JSON.parse(localStorage.getItem('user_info') || 'null') as UserInfo | null
  }),
  actions: {
    setAuth(accessToken: string, refreshToken: string, user: UserInfo) {
      this.accessToken = accessToken
      this.refreshToken = refreshToken
      this.userInfo = user
      localStorage.setItem('access_token', accessToken)
      localStorage.setItem('refresh_token', refreshToken)
      localStorage.setItem('user_info', JSON.stringify(user))
    },
    setUserInfo(user: UserInfo) {
      this.userInfo = user
      localStorage.setItem('user_info', JSON.stringify(user))
    },
    clear() {
      this.accessToken = ''
      this.refreshToken = ''
      this.userInfo = null
      localStorage.removeItem('access_token')
      localStorage.removeItem('refresh_token')
      localStorage.removeItem('user_info')
    }
  }
})

