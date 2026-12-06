<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { listMessages, markAllRead, markRead, unreadCount } from '@/api/messages'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const isAuthPage = computed(() => ['login', 'register'].includes(route.name))

const unread = ref(0)
const messages = ref([])
const loadingMessages = ref(false)
let timer = null

/** 顶部菜单：按角色过滤，未登录只保留首页与帮助入口 */
const navItems = computed(() => {
  const items = [{ path: '/', label: '首页' }]
  if (!auth.isLoggedIn) {
    items.push({ path: '/help', label: '帮助' })
    return items
  }

  const role = auth.role

  if (role === 'STUDENT') {
    items.push({ path: '/my/items', label: '我的失物信息' })
    items.push({ path: '/my/claims', label: '我的认领' })
  }

  if (role === 'ADMIN' || role === 'SUPER_ADMIN') {
    items.push({ path: '/admin/reviews', label: '信息审核' })
    items.push({ path: '/admin/dashboard', label: '统计看板' })
  }

  if (role === 'SUPER_ADMIN') {
    items.push({ path: '/admin/users', label: '用户管理' })
    items.push({ path: '/admin/permissions', label: '权限配置' })
    items.push({ path: '/admin/audit-logs', label: '操作日志' })
  }

  items.push({ path: '/help', label: '帮助' })
  return items
})

/** 只有学生能发布（管理员与超管不参与交易，后端口径一致） */
const canPublish = computed(() => auth.role === 'STUDENT')

const MESSAGE_LABELS = {
  CLAIM_ACCEPTED: { label: '认领已接受', type: 'success' },
  CLAIM_REJECTED: { label: '认领被拒绝', type: 'warning' },
  CLAIM_CANCELLED: { label: '认领已取消', type: 'info' },
  CLAIM_COMPLETED: { label: '交接已完成', type: 'success' },
  SYSTEM: { label: '系统通知', type: 'info' }
}

function messageMeta(type) {
  return MESSAGE_LABELS[type] ?? { label: type, type: 'info' }
}

async function refreshUnread() {
  if (!auth.isLoggedIn) {
    unread.value = 0
    return
  }
  try {
    unread.value = (await unreadCount()) ?? 0
  } catch {
    unread.value = 0
  }
}

async function loadMessages() {
  if (!auth.isLoggedIn) return
  loadingMessages.value = true
  try {
    const data = await listMessages({ page: 1, pageSize: 5 })
    messages.value = data?.content ?? []
  } catch {
    messages.value = []
  } finally {
    loadingMessages.value = false
  }
}

async function handleReadAll() {
  await markAllRead()
  unread.value = 0
  await loadMessages()
  ElMessage.success('已全部标为已读')
}

async function openMessage(message) {
  if (!message.read) {
    await markRead(message.id)
    message.read = true
    refreshUnread()
  }
  if (message.refType === 'CLAIM' && message.refId) {
    router.push('/my/claims')
  }
}

function handleUserCommand(command) {
  if (command !== 'logout') return
  auth.logout()
  unread.value = 0
  messages.value = []
  ElMessage.success('已退出登录')
  router.replace('/login')
}

onMounted(() => {
  refreshUnread()
  timer = window.setInterval(refreshUnread, 60_000)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})

watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) refreshUnread()
  }
)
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
          <el-popover placement="bottom-end" :width="340" trigger="click" @show="loadMessages">
            <template #reference>
              <el-badge :value="unread" :hidden="unread === 0" :max="99" class="layout__bell">
                <el-button text circle aria-label="站内消息">🔔</el-button>
              </el-badge>
            </template>

            <div class="messages">
              <div class="messages__head">
                <span>站内消息</span>
                <el-button link type="primary" :disabled="!unread" @click="handleReadAll">
                  全部已读
                </el-button>
              </div>

              <div v-loading="loadingMessages" class="messages__list">
                <el-empty v-if="!messages.length" description="暂无消息" :image-size="60" />
                <div
                  v-for="message in messages"
                  :key="message.id"
                  class="message"
                  :class="{ 'message--unread': !message.read }"
                  @click="openMessage(message)"
                >
                  <div class="message__top">
                    <el-tag :type="messageMeta(message.type).type" size="small" effect="plain">
                      {{ messageMeta(message.type).label }}
                    </el-tag>
                    <span class="message__time">{{ message.createdAt }}</span>
                  </div>
                  <div class="message__title">{{ message.title }}</div>
                  <div class="message__body">{{ message.body }}</div>
                </div>
              </div>
            </div>
          </el-popover>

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

.layout__bell {
  line-height: 1;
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

.messages__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  margin-bottom: 8px;
}

.messages__list {
  max-height: 360px;
  overflow-y: auto;
}

.message {
  padding: 8px 6px;
  border-top: 1px solid var(--el-border-color-lighter);
  cursor: pointer;
}

.message:hover {
  background: var(--el-fill-color-light);
}

.message--unread .message__title {
  font-weight: 600;
}

.message__top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.message__time {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.message__title {
  margin: 6px 0 2px;
  font-size: 13px;
}

.message__body {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
</style>
