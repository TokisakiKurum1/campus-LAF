import request from '@/utils/request'

/**
 * 站内消息：认领单状态变化时后端会写入消息，这里只做读取与已读标记。
 *
 * 收件人由后端按当前登录用户过滤，前端不需要（也不允许）传 recipientId。
 */
export const listMessages = (params) => request.get('/messages', { params })

export const unreadCount = () => request.get('/messages/unread-count')

export const markRead = (id) => request.post(`/messages/${id}/read`)

export const markAllRead = () => request.post('/messages/read-all')
