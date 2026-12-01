import request from '@/utils/request'

/** 登录：{ studentNo, password } -> { token, tokenType, expiresIn, user } */
export function login(payload) {
  return request.post('/auth/login', payload)
}

/** 注册：{ studentNo, nickname, password } -> user */
export function register(payload) {
  return request.post('/auth/register', payload)
}

/** 当前登录用户（含角色与权限点） */
export function fetchMe() {
  return request.get('/auth/me')
}
