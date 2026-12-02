/**
 * 展示层的格式化工具：只做纯函数，不碰状态。
 */

export const ITEM_TYPES = [
  { value: 'LOST', label: '寻物启事', tip: '我丢了东西，请大家帮忙留意' },
  { value: 'FOUND', label: '失物招领', tip: '我捡到了东西，等待失主认领' }
]

export function typeLabel(type) {
  return ITEM_TYPES.find((item) => item.value === type)?.label ?? type
}

export function typeTagType(type) {
  return type === 'LOST' ? 'warning' : 'success'
}

/** 后端时间已是 yyyy-MM-dd HH:mm:ss，这里只做「刚刚 / N 分钟前」的轻度润色 */
export function formatDateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

export function fromNow(value) {
  if (!value) return ''
  const time = new Date(String(value).replace(' ', 'T')).getTime()
  if (Number.isNaN(time)) return ''
  const diff = Date.now() - time
  if (diff < 0) return ''
  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour
  if (diff < minute) return '刚刚'
  if (diff < hour) return `${Math.floor(diff / minute)} 分钟前`
  if (diff < day) return `${Math.floor(diff / hour)} 小时前`
  if (diff < 7 * day) return `${Math.floor(diff / day)} 天前`
  return formatDateTime(value).slice(0, 10)
}

export function maskPhone(phone) {
  if (!phone) return '—'
  return phone.length === 11 ? `${phone.slice(0, 3)}****${phone.slice(-4)}` : '***'
}
