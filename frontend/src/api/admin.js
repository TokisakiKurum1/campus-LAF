import request from '@/utils/request'

/**
 * 后台接口：审核队列、用户管理、权限矩阵。
 *
 * 权限点分工（与后端一致）：
 *   review:list / review:approve / review:reject —— 信息审核
 *   item:takedown                               —— 违规下架
 *   admin:list                                  —— 用户列表、权限矩阵（只读）
 *   admin:create                                —— 改角色（仅超管）
 */
export const listPendingReviews = (params) => request.get('/admin/reviews', { params })

export const approveItem = (itemId) => request.post(`/admin/reviews/${itemId}/approve`)

export const rejectItem = (itemId, reason) => request.post(`/admin/reviews/${itemId}/reject`, { reason })

export const takedownItem = (itemId, reason) => request.post(`/admin/items/${itemId}/takedown`, { reason })

export const listUsers = (params) => request.get('/admin/users', { params })

export const updateUserRole = (userId, role) => request.put(`/admin/users/${userId}/roles`, { role })

/** 只读矩阵：数据源是后端 RoleAuthority，不是可在线编辑的配置表 */
export const listPermissionMatrix = () => request.get('/admin/permissions')

/**
 * 批量审核：一次最多 50 条，action 只能是 APPROVE / REJECT。
 * 返回 { processed, skipped, skippedIds }，被跳过的通常是状态已变或已被别人处理。
 */
export const batchReview = (itemIds, action, reason) =>
  request.post('/admin/reviews/batch', { itemIds, action, reason })

/** 统计看板：管理员（review:list）与超管（admin:list）都可读 */
export const fetchStats = () => request.get('/admin/stats')

/**
 * 审计日志（SA-02，仅超管）：
 * 参数 operatorId / action / targetType / targetId / from / to（yyyy-MM-dd）都可选。
 */
export const listAuditLogs = (params) => request.get('/admin/audit-logs', { params })
