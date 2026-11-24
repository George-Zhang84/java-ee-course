import axios from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'newshub_token'
export const USER_KEY = 'newshub_user'

const http = axios.create({
  baseURL: '/api',
  timeout: 20000
})

let redirecting = false

function handleUnauthorized () {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  if (redirecting) return
  redirecting = true
  const current = window.location.pathname + window.location.search
  if (!current.startsWith('/login')) {
    window.location.href = `/login?redirect=${encodeURIComponent(current)}`
  }
  setTimeout(() => { redirecting = false }, 1200)
}

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body.code === 'number') {
      if (body.code === 0) return body.data
      if (body.code === 1002) {
        handleUnauthorized()
        ElMessage.warning(body.message || '登录状态已失效')
        return Promise.reject(new Error(body.message || '未登录'))
      }
      ElMessage.error(body.message || '请求失败')
      const error = new Error(body.message || '请求失败')
      error.code = body.code
      error.traceId = body.traceId
      return Promise.reject(error)
    }
    return body
  },
  (error) => {
    if (error.response?.status === 401) {
      handleUnauthorized()
      ElMessage.warning('登录状态已失效，请重新登录')
    } else if (error.response?.status === 403) {
      ElMessage.error('没有权限执行该操作')
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请稍后重试')
    } else {
      ElMessage.error(error.response?.data?.message || '网络异常，请检查后端是否启动')
    }
    return Promise.reject(error)
  }
)

export default http
