import request from '@/utils/request'

/**
 * 健康检查：GET /api/health
 * 成功后 request 拦截器已解包，直接拿到 { status, time }
 */
export function fetchHealth() {
  return request.get('/health')
}
