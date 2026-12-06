<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { listAuditLogs } from '@/api/admin'
import { formatDateTime } from '@/utils/format'

/** 动作白名单与文案：与后端 ck_audit_action 的取值保持一致 */
const ACTION_OPTIONS = [
  { value: 'ITEM_APPROVE', label: '信息审核通过' },
  { value: 'ITEM_REJECT', label: '信息被驳回' },
  { value: 'ITEM_TAKEDOWN', label: '违规下架' },
  { value: 'ITEM_BATCH_APPROVE', label: '批量通过' },
  { value: 'ITEM_BATCH_REJECT', label: '批量驳回' },
  { value: 'ADMIN_CREATE', label: '创建管理员' },
  { value: 'ADMIN_ROLE_UPDATE', label: '修改账号角色' },
  { value: 'LOGIN', label: '登录' },
  { value: 'LOGOUT', label: '退出登录' }
]

const ACTION_LABELS = Object.fromEntries(ACTION_OPTIONS.map((item) => [item.value, item.label]))

const ACTION_TAG_TYPES = {
  ITEM_APPROVE: 'success',
  ITEM_REJECT: 'warning',
  ITEM_TAKEDOWN: 'danger',
  ITEM_BATCH_APPROVE: 'success',
  ITEM_BATCH_REJECT: 'warning',
  ADMIN_CREATE: 'primary',
  ADMIN_ROLE_UPDATE: 'danger',
  LOGIN: 'info',
  LOGOUT: 'info'
}

const TARGET_OPTIONS = [
  { value: 'ITEM', label: '失物信息' },
  { value: 'CLAIM', label: '认领单' },
  { value: 'USER', label: '账号' }
]

const TARGET_LABELS = Object.fromEntries(TARGET_OPTIONS.map((item) => [item.value, item.label]))

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 20, action: '', targetType: '', range: null })

const detailDialog = ref(false)
const detailRow = ref(null)

const detailText = computed(() => {
  if (!detailRow.value?.detailJson) return '这条记录没有附加详情'
  try {
    return JSON.stringify(JSON.parse(detailRow.value.detailJson), null, 2)
  } catch {
    return detailRow.value.detailJson
  }
})

function buildParams() {
  const [from, to] = query.range ?? []
  return {
    page: query.page,
    pageSize: query.pageSize,
    action: query.action || undefined,
    targetType: query.targetType || undefined,
    from: from || undefined,
    to: to || undefined
  }
}

async function fetchData() {
  loading.value = true
  try {
    const data = await listAuditLogs(buildParams())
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

function reset() {
  query.action = ''
  query.targetType = ''
  query.range = null
  query.page = 1
  fetchData()
}

function changePage(page) {
  query.page = page
  fetchData()
}

function openDetail(row) {
  detailRow.value = row
  detailDialog.value = true
}

onMounted(fetchData)
</script>

<template>
  <div class="audit">
    <div class="head">
      <div>
        <h2>操作日志</h2>
        <p class="head__tip">
          审核、下架、改角色等管理动作都会留痕，只增不改。可按动作、对象与日期范围追溯「谁在什么时候对哪条内容做了什么」。
        </p>
      </div>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-select v-model="query.action" placeholder="全部动作" clearable class="toolbar__select" @change="search">
          <el-option v-for="item in ACTION_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>

        <el-select
          v-model="query.targetType"
          placeholder="全部对象"
          clearable
          class="toolbar__select"
          @change="search"
        >
          <el-option v-for="item in TARGET_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>

        <el-date-picker
          v-model="query.range"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          class="toolbar__date"
          @change="search"
        />

        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>

        <el-table-column label="操作人" width="150">
          <template #default="{ row }">
            <span v-if="row.operatorId">{{ row.operatorNickname || '未知用户' }} #{{ row.operatorId }}</span>
            <span v-else class="system">系统</span>
          </template>
        </el-table-column>

        <el-table-column label="动作" width="140">
          <template #default="{ row }">
            <el-tag :type="ACTION_TAG_TYPES[row.action] || 'info'" size="small" effect="plain">
              {{ ACTION_LABELS[row.action] || row.action }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="对象" width="150">
          <template #default="{ row }">
            {{ TARGET_LABELS[row.targetType] || row.targetType }} #{{ row.targetId }}
          </template>
        </el-table-column>

        <el-table-column label="原因" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.reason || '—' }}</template>
        </el-table-column>

        <el-table-column label="详情" width="90">
          <template #default="{ row }">
            <el-button v-if="row.detailJson" link type="primary" @click="openDetail(row)">查看</el-button>
            <span v-else class="system">—</span>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="没有符合条件的操作记录" />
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

    <el-dialog v-model="detailDialog" title="操作详情" width="520px">
      <div v-if="detailRow" class="detail">
        <p class="detail__line">
          {{ formatDateTime(detailRow.createdAt) }} · {{ detailRow.operatorNickname || '系统' }} ·
          {{ ACTION_LABELS[detailRow.action] || detailRow.action }}
        </p>
        <pre class="detail__json">{{ detailText }}</pre>
      </div>
      <template #footer>
        <el-button type="primary" @click="detailDialog = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.audit {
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
  max-width: 720px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--el-text-color-secondary);
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}

.toolbar__select {
  width: 160px;
}

.toolbar__date {
  max-width: 300px;
}

.system {
  color: var(--el-text-color-secondary);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail__line {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.detail__json {
  margin: 0;
  padding: 12px;
  max-height: 320px;
  overflow: auto;
  font-size: 12px;
  line-height: 1.6;
  background: var(--el-fill-color-light);
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
