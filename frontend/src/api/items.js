import request from '@/utils/request'

/**
 * 失物信息相关接口。
 *
 * 统一约定：列表类返回 { content, page, size, totalElements, totalPages, first, last }，
 * 页面里不要再自己算分页，直接用后端给的这几个字段。
 */
export const listItems = (params) => request.get('/items', { params })

export const getItem = (id) => request.get(`/items/${id}`)

export const createItem = (data) => request.post('/items', data)

export const updateItem = (id, data) => request.put(`/items/${id}`, data)

export const resubmitItem = (id) => request.post(`/items/${id}/resubmit`)

export const relistItem = (id) => request.post(`/items/${id}/relist`)

/* 主动关闭：有进行中的认领时后端返回 40901，页面需提示先处理 */
export const closeItem = (id, reason) => request.post(`/items/${id}/close`, { reason })

/* 复制再发布：从已关闭/已过期/已驳回的记录复制出一条新的待审核信息 */
export const duplicateItem = (id) => request.post(`/items/${id}/duplicate`)

/* 续期：仅到期前 3 天内可续，成功后到期时间顺延 30 天 */
export const renewItem = (id) => request.post(`/items/${id}/renew`)

/* 我的发布：所有状态都能看到，联系方式不脱敏 */
export const listMyItems = (params) => request.get('/items/mine', { params })

export const getMyItem = (id) => request.get(`/items/mine/${id}`)

/* 字典：分类与地点，未登录也可取（后端已放行） */
export const listCategories = () => request.get('/dict/categories')

export const listLocations = () => request.get('/dict/locations')

/**
 * 图片上传：单张 ≤2MB，只收 jpg/png/webp。
 * 后端会校验文件头魔数，前端这里只做一次预检，减少无谓请求。
 */
export const uploadImage = (file) => {
  const form = new FormData()
  form.append('file', file)
  return request.post('/uploads/image', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
