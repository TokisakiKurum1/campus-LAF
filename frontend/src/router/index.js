import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

// meta 约定：
//   requiresAuth —— 必须登录
//   roles        —— 允许访问的角色（未登录时先按 requiresAuth 处理）
//   guestOnly    —— 已登录用户访问 /login、/register 时直接回首页
const routes = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/ItemListView.vue'),
    meta: { title: '首页' }
  },
  {
    path: '/items/new',
    name: 'item-create',
    component: () => import('@/views/ItemFormView.vue'),
    meta: { title: '发布失物信息', requiresAuth: true, roles: ['STUDENT'] }
  },
  {
    path: '/items/:id(\\d+)',
    name: 'item-detail',
    component: () => import('@/views/ItemDetailView.vue'),
    meta: { title: '信息详情' }
  },
  {
    path: '/items/:id(\\d+)/edit',
    name: 'item-edit',
    component: () => import('@/views/ItemFormView.vue'),
    meta: { title: '编辑失物信息', requiresAuth: true, roles: ['STUDENT'] }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录', guestOnly: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册', guestOnly: true }
  },
  {
    path: '/help',
    name: 'help',
    component: () => import('@/views/HelpView.vue'),
    meta: { title: '帮助中心' }
  },
  {
    path: '/my/items',
    name: 'my-items',
    component: () => import('@/views/MyItemsView.vue'),
    meta: { title: '我的失物信息', requiresAuth: true, roles: ['STUDENT'] }
  },
  {
    path: '/my/claims',
    name: 'my-claims',
    component: () => import('@/views/MyClaimsView.vue'),
    meta: { title: '我的认领', requiresAuth: true, roles: ['STUDENT'] }
  },
  {
    path: '/admin/reviews',
    name: 'admin-reviews',
    component: () => import('@/views/admin/AdminReviewView.vue'),
    meta: { title: '信息审核', requiresAuth: true, roles: ['ADMIN', 'SUPER_ADMIN'] }
  },
  {
    path: '/admin/dashboard',
    name: 'admin-dashboard',
    component: () => import('@/views/admin/AdminDashboardView.vue'),
    meta: { title: '统计看板', requiresAuth: true, roles: ['ADMIN', 'SUPER_ADMIN'] }
  },
  {
    path: '/admin/users',
    name: 'admin-users',
    component: () => import('@/views/admin/AdminUsersView.vue'),
    meta: { title: '用户管理', requiresAuth: true, roles: ['SUPER_ADMIN'] }
  },
  {
    path: '/admin/permissions',
    name: 'admin-permissions',
    component: () => import('@/views/admin/AdminPermissionsView.vue'),
    meta: { title: '权限配置', requiresAuth: true, roles: ['SUPER_ADMIN'] }
  },
  {
    path: '/admin/audit-logs',
    name: 'admin-audit-logs',
    component: () => import('@/views/admin/AdminAuditView.vue'),
    meta: { title: '操作日志', requiresAuth: true, roles: ['SUPER_ADMIN'] }
  },
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('@/views/ForbiddenView.vue'),
    meta: { title: '无权访问' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { path: '/' }
  }

  // 有 token 但刷新后 user 为空：先换回用户信息（角色、权限点以服务端为准）
  if (auth.token && !auth.user) {
    try {
      await auth.loadMe()
    } catch {
      auth.clearSession()
    }
  }

  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (to.meta.roles?.length && !to.meta.roles.includes(auth.role)) {
    return { path: '/403' }
  }

  return true
})

router.afterEach((to) => {
  document.title = to.meta?.title ? `${to.meta.title} · 校园失物招领` : '校园失物招领'
})

export default router
