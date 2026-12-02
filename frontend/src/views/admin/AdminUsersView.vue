<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listUsers, updateUserRole } from '@/api/admin'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/format'

const auth = useAuthStore()

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, keyword: '' })
const savingId = ref(null)

const ROLES = [
  { value: 'STUDENT', label: '学生' },
  { value: 'ADMIN', label: '管理员' },
  { value: 'SUPER_ADMIN', label: '超级管理员' }
]

async function fetchData() {
  loading.value = true
  try {
    const data = await listUsers({
      page: query.page,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined
    })
    rows.value = data?.content ?? []
    total.value = data?.totalElements ?? 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  fetchData()
}

async function handleRoleChange(row, role) {
  if (role === row.role) return
  if (row.id === auth.user?.id) {
    ElMessage.warning('不能修改自己的角色，请让其他超级管理员操作')
    return
  }
  savingId.value = row.id
  try {
    await updateUserRole(row.id, role)
    ElMessage.success(`已把 ${row.nickname || row.studentNo} 的角色改为「${ROLES.find((r) => r.value === role)?.label}」`)
    fetchData()
  } catch {
    // 失败时回读列表，避免下拉显示与服务端不一致
    fetchData()
  } finally {
    savingId.value = null
  }
}

function changePage(page) {
  query.page = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="users">
    <div class="head">
      <div>
        <h2>用户管理</h2>
        <p class="head__tip">
          仅超级管理员可改角色；每次变更都会写入审计日志。为避免误操作锁死账号，不能修改自己的角色。
        </p>
      </div>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="按学号或昵称搜索"
          clearable
          class="toolbar__search"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button type="primary" @click="search">搜索</el-button>
        <el-tag type="info" effect="plain">共 {{ total }} 个账号</el-tag>
      </div>

      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column prop="studentNo" label="学号" width="130" />
        <el-table-column prop="nickname" label="昵称" min-width="140" />
        <el-table-column label="当前角色" width="110">
          <template #default="{ row }">
            <el-tag :type="row.role === 'STUDENT' ? 'info' : row.role === 'ADMIN' ? 'warning' : 'danger'" effect="plain" size="small">
              {{ row.roleLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.verified ? 'success' : 'info'" size="small" effect="plain">
              {{ row.verified ? '已认证' : '未认证' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="调整角色" width="170" fixed="right">
          <template #default="{ row }">
            <el-select
              :model-value="row.role"
              size="small"
              :loading="savingId === row.id"
              :disabled="row.id === auth.user?.id"
              @change="(value) => handleRoleChange(row, value)"
            >
              <el-option v-for="role in ROLES" :key="role.value" :label="role.label" :value="role.value" />
            </el-select>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="没有匹配的账号" />
        </template>
      </el-table>

      <div v-if="total > query.pageSize" class="pager">
        <el-pagination
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="query.pageSize"
          :current-page="query.page"
          @current-change="changePage"
        />
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.users {
  display: flex;
  flex-direction: column;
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
}

.toolbar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.toolbar__search {
  flex: 1 1 280px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
