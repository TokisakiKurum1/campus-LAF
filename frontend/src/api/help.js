import request from '@/utils/request'

/**
 * 帮助中心：内容是后台维护的字典数据（取件流程、地点、时间、常见问题），
 * 未登录也能看，所以不需要带 token 的特殊处理。
 */
export const fetchHelp = () => request.get('/help')
