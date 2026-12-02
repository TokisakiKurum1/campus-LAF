<script setup>
import { computed } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const isAuthPage = computed(() => ['login', 'register'].includes(route.name))

/** 顶部菜单：按角色过滤，未登录只保留首页入口 */
const navItems = computed(() => {
  const items = [{ path: '/', label: '首页' }]
  if (!auth.isLoggedIn) return items

  const role = auth.role

  if (role === 'STUDENT') {
    items.push({ path: '/my/items', label: '我的失物信息' })
    items.push({ path: '/my/claims', label: '我的认领' })
  }

  if (role === 'ADMIN' || role === 'SUPER_ADMIN') {
    items.push({ path: '/admin/reviews', label: '信息审核' })
  }

  if (role === 'SUPER_ADMIN') {
    items.push({ path: '/admin/users', label: '用户管理' })
    items.push({ path: '/admin/permissions', label: '权限配置' })
  }

  return items
})

/** 只有学生能发布（管理员与超管不参与交易，后端口径一致） */
const canPublish = computed(() => auth.role === 'STUDENT')

function handleUserCommand(command) {
  if (command !== 'logout') return
  auth.logout()
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<template>
  <el-container class="layout">
    <el-header class="layout__header">
      <div class="layout__left">
        <RouterLink to="/" class="layout__brand">校园失物招领</RouterLink>

        <el-menu
          v-if="navItems.length"
          mode="horizontal"
          router
          :default-active="route.path"
          :ellipsis="false"
          class="layout__menu"
        >
          <el-menu-item v-for="item in navItems" :key="item.path" :index="item.path">
            {{ item.label }}
          </el-menu-item>
        </el-menu>
      </div>

      <div class="layout__right">
        <el-button v-if="canPublish" type="primary" round @click="router.push('/items/new')">
          + 发布
        </el-button>

        <template v-if="auth.isLoggedIn">
          <el-tag size="small" effect="plain" class="layout__role">{{ auth.roleLabel }}</el-tag>
          <el-dropdown trigger="click" @command="handleUserCommand">
            <span class="layout__user">
              {{ auth.displayName }}
              <span class="layout__arrow">▾</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>

        <template v-else-if="!isAuthPage">
          <el-button text @click="router.push('/login')">登录</el-button>
          <el-button type="primary" @click="router.push('/register')">注册</el-button>
        </template>
      </div>
    </el-header>

    <el-main class="layout__main">
      <RouterView />
    </el-main>

    <el-footer class="layout__footer">
      校园失物招领 · Vue 3 + Vite + Element Plus
    </el-footer>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100vh;
}

.layout__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid var(--el-border-color-light);
  background: #fff;
}

.layout__left {
  display: flex;
  align-items: center;
  gap: 24px;
  min-width: 0;
}

.layout__brand {
  font-size: 18px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-decoration: none;
  white-space: nowrap;
}

.layout__menu {
  border-bottom: none;
}

.layout__right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.layout__role {
  white-space: nowrap;
}

.layout__user {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  color: var(--el-text-color-regular);
  font-size: 14px;
}

.layout__arrow {
  font-size: 12px;
}

.layout__main {
  max-width: 960px;
  width: 100%;
  margin: 0 auto;
  padding: 24px 20px;
}

.layout__footer {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  border-top: 1px solid var(--el-border-color-light);
}
</style>
