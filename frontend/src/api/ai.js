import request from '@/utils/request'

/**
 * 发布页：根据标题/描述推荐分类与地点。
 *
 * 返回 { available, categories[], locations[], note }；
 * available=false 表示后端未配置模型，前端只需提示，不影响手动填写。
 */
export function suggestCategory(payload) {
  return request.post('/ai/suggest-category', payload)
}

/** 某条信息的"可能相关"列表（公开接口，AI 关闭时返回空数组）。 */
export function fetchSimilarItems(itemId) {
  return request.get(`/ai/items/${itemId}/similar`)
}

/** 管理端审核预检：规则命中 + 模型风险评估（只读，不改变状态）。 */
export function fetchAiCheck(itemId) {
  return request.get(`/admin/reviews/${itemId}/ai-check`)
}

/** 管理端看板简报：三句话摘要，10 分钟内走缓存。 */
export function fetchInsight() {
  return request.get('/admin/stats/insight')
}
