import request from '@/utils/request'

/**
 * 认领单相关接口。
 *
 * 术语对照：界面上的「认领申请」= claim，「发布者」= publisher，「申请人」= claimant。
 * 状态机在后端 OrderStatusMachine，前端只负责按状态决定按钮是否可点，
 * 真正的合法性仍由后端兜底（非法流转返回 40901）。
 */
export const createClaim = (itemId, data) => request.post(`/items/${itemId}/claims`, data)

export const listReceivedClaims = (itemId, params) => request.get(`/items/${itemId}/claims`, { params })

/** role: buyer（我发起的）| seller（别人对我的发布发起的） */
export const listMyClaims = (params) => request.get('/claims/mine', { params })

export const getClaim = (id) => request.get(`/claims/${id}`)

export const acceptClaim = (id) => request.post(`/claims/${id}/accept`)

export const rejectClaim = (id, reason) => request.post(`/claims/${id}/reject`, { reason })

export const withdrawClaim = (id) => request.post(`/claims/${id}/withdraw`)

export const cancelClaim = (id, reason) => request.post(`/claims/${id}/cancel`, { reason: reason || null })

export const confirmClaim = (id) => request.post(`/claims/${id}/confirm`)

/* 交接表单（S-08）：双方都可读写，每次保存保留一个历史版本 */
export const getHandover = (claimId) => request.get(`/claims/${claimId}/handover`)

export const saveHandover = (claimId, data) => request.put(`/claims/${claimId}/handover`, data)

export const listHandoverHistory = (claimId) => request.get(`/claims/${claimId}/handover/history`)

/* 评价：只能在认领单 COMPLETED 后提交一次 */
export const createReview = (claimId, data) => request.post(`/claims/${claimId}/reviews`, data)

export const listUserReviews = (userId, params) => request.get(`/users/${userId}/reviews`, { params })
