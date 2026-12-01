import axios from 'axios'
import { ElMessage } from 'element-plus'
import { emitUnauthorized } from '@/utils/authEvents'

// 后端统一返回：{ code, message, data }，code === 0 视为成功
const TOKEN_KEY = 'laf.token'
// 40101 未登录 / 40102 令牌过期 / 40103 令牌无效 —— 需要清登录态并跳登录页
const AUTH_ERROR_CODES = [40101, 40102, 40103]

const service = axios.create({
  baseURL: '/api',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' }
})

service.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    const body = response.data
    // 非统一结构（文件下载、纯文本等）原样返回
    if (!body || typeof body !== 'object' || !('code' in body)) {
      return body
    }
    if (body.code === 0) {
      return body.data
    }
    if (AUTH_ERROR_CODES.includes(body.code)) {
      emitUnauthorized()
      return Promise.reject(new Error(body.message || '登录状态已失效'))
    }
    ElMessage.error(body.message || '请求失败')
    return Promise.reject(new Error(body.message || `业务错误码 ${body.code}`))
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const bizCode = body && typeof body === 'object' ? body.code : undefined

    // 登录失败也是 401（code 40104），不能当登录态失效处理，否则提示会被吞掉
    const authFailure =
      AUTH_ERROR_CODES.includes(bizCode) ||
      (status === 401 && bizCode === undefined)

    if (authFailure) {
      emitUnauthorized()
      return Promise.reject(error)
    }

    if (body && typeof body === 'object' && body.message) {
      ElMessage.error(body.message)
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请稍后重试')
    } else {
      ElMessage.error('后端未连接或网络异常')
    }
    return Promise.reject(error)
  }
)

export default service
