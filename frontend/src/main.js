import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus, { ElMessage } from 'element-plus'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import { setUnauthorizedHandler } from './utils/authEvents'
import './styles/main.css'

const app = createApp(App)
const pinia = createPinia()

// Pinia 必须先于 router 安装：路由守卫里会用到 useAuthStore()
app.use(pinia)
app.use(router)
app.use(ElementPlus)

// 响应拦截器发现 401 / 令牌失效时，由这里统一清登录态并跳登录页
setUnauthorizedHandler(async () => {
  const auth = useAuthStore()
  auth.clearSession()

  const current = router.currentRoute.value
  if (current.name !== 'login') {
    ElMessage.error('登录状态已失效，请重新登录')
    await router.replace({ path: '/login', query: { redirect: current.fullPath } })
  }
})

app.mount('#app')
