import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

export function clearAuth() {
  localStorage.removeItem('access_token')
  localStorage.removeItem('refresh_token')
  localStorage.removeItem('user_info')
}

let refreshing: Promise<string | null> | null = null

async function tryRefresh(): Promise<string | null> {
  const refreshToken = localStorage.getItem('refresh_token')
  if (!refreshToken) return null
  try {
    const res = await axios.post('/api/auth/refresh', { refreshToken })
    if (res.data && res.data.code === 0) {
      localStorage.setItem('access_token', res.data.data.accessToken)
      localStorage.setItem('refresh_token', res.data.data.refreshToken)
      return res.data.data.accessToken
    }
  } catch {
    /* ignore */
  }
  return null
}

http.interceptors.request.use(config => {
  const token = localStorage.getItem('access_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  async response => {
    if (response.data instanceof Blob) {
      return response
    }
    const body = response.data
    if (body && body.code === 0) {
      return body
    }
    const requestUrl = response.config.url || ''
    const isAuthRequest = requestUrl.includes('/auth/login') || requestUrl.includes('/auth/register')
    if (isAuthRequest) {
      ElMessage.error((body && body.message) || '请求失败')
      return Promise.reject(new Error((body && body.message) || '请求失败'))
    }
    if (body && body.code === 401) {
      refreshing = refreshing || tryRefresh()
      const token = await refreshing
      refreshing = null
      if (token) {
        response.config.headers.Authorization = `Bearer ${token}`
        return http(response.config)
      }
      clearAuth()
      window.location.href = '/login'
    }
    ElMessage.error((body && body.message) || '请求失败')
    return Promise.reject(new Error((body && body.message) || '请求失败'))
  },
  async error => {
    const status = error.response && error.response.status
    if (status === 401) {
      refreshing = refreshing || tryRefresh()
      const token = await refreshing
      refreshing = null
      if (token) {
        error.config.headers.Authorization = `Bearer ${token}`
        return http(error.config)
      }
      clearAuth()
      window.location.href = '/login'
    } else {
      const message = (error.response && error.response.data && error.response.data.message) || '网络错误'
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export default http

