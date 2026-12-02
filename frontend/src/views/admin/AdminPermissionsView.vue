<script setup>
import { computed, onMounted, ref } from 'vue'
import { listPermissionMatrix } from '@/api/admin'

const loading = ref(false)
const roles = ref([])

const MODULE_LABELS = {
  auth: '认证',
  item: '失物信息',
  dict: '字典',
  help: '帮助页',
  upload: '上传',
  claim: '认领单',
  handover: '交接',
  review: '信息审核',
  admin: '后台管理',
  audit: '审计',
  evaluation: '评价'
}

async function fetchData() {
  loading.value = true
  try {
    roles.value = (await listPermissionMatrix()) ?? []
  } finally {
    loading.value = false
  }
}

/** 所有权限点的并集，按「模块 → 动作」排序，用于渲染矩阵行 */
const permissionRows = computed(() => {
  const codes = new Set()
  roles.value.forEach((role) => (role.permissions ?? []).forEach((code) => codes.add(code)))
  return [...codes]
    .sort((a, b) => a.localeCompare(b))
    .map((code) => {
      const [module, action] = code.split(':')
      return { code, module, action, moduleLabel: MODULE_LABELS[module] ?? module }
    })
})

const roleColumns = computed(() => roles.value.map((role) => role.role))

function hasPermission(role, code) {
  return Boolean(roles.value.find((item) => item.role === role)?.permissions?.includes(code))
}

function roleTagType(role) {
  if (role === 'SUPER_ADMIN') return 'danger'
  if (role === 'ADMIN') return 'warning'
  if (role === 'STUDENT') return 'success'
  return 'info'
}

onMounted(fetchData)
</script>

<template>
  <div class="perms">
    <div class="head">
      <div>
        <h2>权限配置</h2>
        <p class="head__tip">
          这里展示的是代码里登记的角色权限矩阵，只读。鉴权以代码常量为准（编译期可校验），
          下方清单供运营核对，不影响线上判定。
        </p>
      </div>
      <el-button @click="fetchData">刷新</el-button>
    </div>

    <div v-loading="loading" class="cards">
      <el-card v-for="role in roles" :key="role.role" shadow="never" class="role-card">
        <div class="role-card__head">
          <el-tag :type="roleTagType(role.role)" effect="dark">{{ role.roleLabel }}</el-tag>
          <span class="role-card__code">{{ role.role }}</span>
        </div>
        <div class="role-card__num">{{ role.count }} 个权限点</div>
        <div class="role-card__list">
          <el-tag
            v-for="code in role.permissions"
            :key="code"
            size="small"
            effect="plain"
            class="chip"
          >
            {{ code }}
          </el-tag>
        </div>
      </el-card>
    </div>

    <el-card shadow="never">
      <template #header>
        <div class="matrix__header">
          <span>权限矩阵</span>
          <span class="matrix__count">共 {{ permissionRows.length }} 个权限点</span>
        </div>
      </template>

      <el-table :data="permissionRows" v-loading="loading" style="width: 100%" size="small">
        <el-table-column label="模块" width="130">
          <template #default="{ row }">{{ row.moduleLabel }}</template>
        </el-table-column>
        <el-table-column prop="code" label="权限点" min-width="180" />
        <el-table-column
          v-for="role in roleColumns"
          :key="role"
          :label="roles.find((r) => r.role === role)?.roleLabel"
          width="120"
          align="center"
        >
          <template #default="{ row }">
            <el-icon v-if="hasPermission(role, row.code)" color="#67c23a"><i class="dot">✓</i></el-icon>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.perms {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.head h2 {
  margin: 0 0 6px;
  font-size: 20px;
}

.head__tip {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  max-width: 720px;
  line-height: 1.6;
}

.cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 14px;
}

.role-card__head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.role-card__code {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.role-card__num {
  font-size: 13px;
  color: var(--el-text-color-regular);
  margin-bottom: 10px;
}

.role-card__list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 150px;
  overflow: auto;
}

.chip {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.matrix__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.matrix__count {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.dot {
  font-style: normal;
  font-weight: 700;
  color: #67c23a;
}

.muted {
  color: var(--el-text-color-placeholder);
}
</style>
