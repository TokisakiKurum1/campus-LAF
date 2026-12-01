/**
 * 极简事件总线：让 axios 拦截器在登录态失效时通知应用层。
 *
 * 为什么不用 import router / useAuthStore：
 * request.js 被 api/* 引用，api 被 store 引用，store 又在 router 守卫里用，
 * 直接互相 import 会形成循环依赖。这里只留一个可注册的回调，由 main.js 装配。
 */
let unauthorizedHandler = null

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

export function emitUnauthorized() {
  if (typeof unauthorizedHandler === 'function') {
    unauthorizedHandler()
  }
}
