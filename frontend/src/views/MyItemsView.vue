<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  closeItem,
  duplicateItem,
  listMyItems,
  relistItem,
  renewItem,
  resubmitItem
} from '@/api/items'
import { useDictStore } from '@/stores/dict'
import StatusTag from '@/components/StatusTag.vue'
import ItemImage from '@/components/ItemImage.vue'
import { formatDateTime, typeLabel } from '@/utils/format'

const router = useRouter()
const dict = useDictStore()

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10 })

const EDITABLE = ['PENDING_REVIEW', 'REJECTED', 'PUBLISHED']
const CLOSABLE = ['PUBLISHED', 'CLAIMING']
const DUPLICABLE = ['CLOSED', 'EXPIRED', 'REJECTED']
const RENEWABLE = ['PUBLISHED', 'CLAIMING']

async function fetchData() {
  loading.value = true
  try {
    const data = await listMyItems({ page: query.page, pageSize: query.pageSize })
    rows.value = data?.content ?? []
    total.value = data?.totalElements ?? 0
  } finally {
    loading.value = false
  }
}

function canEdit(row) {
  return EDITABLE.includes(row.status)
}

async function handleResubmit(row) {
  await ElMessageBox.confirm('重新提交后信息将进入待审核队列，确认继续？', '重新提交审核', {
    type: 'warning'
  })
  await resubmitItem(row.id)
  ElMessage.success('已提交审核')
  fetchData()
}

async function handleRelist(row) {
  await ElMessageBox.confirm('重新上架后需要管理员重新审核，确认继续？', '重新上架', {
    type: 'warning'
  })
  await relistItem(row.id)
  ElMessage.success('已提交审核')
  fetchData()
}

async function handleClose(row) {
  const { value } = await ElMessageBox.prompt(
    '关闭后该信息不再对外展示；如果还有进行中的认领，需要先处理完再关闭。',
    '关闭信息',
    { inputPlaceholder: '关闭原因（可选，例如：已经找到）', inputValue: '', type: 'warning' }
  )
  await closeItem(row.id, value || null)
  ElMessage.success('已关闭')
  fetchData()
}

async function handleDuplicate(row) {
  await ElMessageBox.confirm(
    '会复制出一条新的待审核信息（图片一起复制），原记录保持不变。',
    '复制再发布',
    { type: 'info' }
  )
  const created = await duplicateItem(row.id)
  ElMessage.success('已复制为新草稿，等待审核')
  fetchData()
  if (created?.id) router.push(`/items/${created.id}/edit`)
}

async function handleRenew(row) {
  await ElMessageBox.confirm(
    '续期会把过期时间顺延 30 天；后端只允许在到期前 3 天内操作。',
    '续期',
    { type: 'info' }
  )
  await renewItem(row.id)
  ElMessage.success('已续期 30 天')
  fetchData()
}

function changePage(page) {
  query.page = page
  fetchData()
}

onMounted(async () => {
  await dict.load()
  fetchData()
})
</script>

<template>
  <div class="my-items">
    <div class="head">
      <div>
        <h2>我的失物信息</h2>
        <p class="head__tip">
          这里能看到你发布的全部信息及其审核/认领状态；可关闭、复制再发布、到期前续期。
        </p>
      </div>
      <el-button type="primary" @click="router.push('/items/new')">发布新信息</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column label="封面" width="86">
          <template #default="{ row }">
            <div class="thumb">
              <ItemImage :src="row.images?.[0]" ratio="1 / 1" fit="cover" :icon="row.type === 'LOST' ? '🔍' : '🎁'" />
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="title" label="标题" min-width="200">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="router.push(`/items/${row.id}`)">
              {{ row.title }}
            </el-link>
            <div class="sub">{{ row.images?.length ? `${row.images.length} 张图片` : '无图片' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="类型" width="106">
          <template #default="{ row }">
            <el-tag :type="row.type === 'LOST' ? 'warning' : 'success'" effect="plain" size="small">
              {{ typeLabel(row.type) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>

        <el-table-column label="分类" width="110">
          <template #default="{ row }">{{ dict.categoryName(row.categoryId) }}</template>
        </el-table-column>

        <el-table-column label="发布时间" width="166">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/items/${row.id}`)">查看</el-button>
            <el-button v-if="canEdit(row)" link type="primary" @click="router.push(`/items/${row.id}/edit`)">
              编辑
            </el-button>
            <el-button v-if="row.status === 'REJECTED'" link type="warning" @click="handleResubmit(row)">
              重新提交
            </el-button>
            <el-button v-if="row.status === 'TAKEN_DOWN'" link type="warning" @click="handleRelist(row)">
              重新上架
            </el-button>
            <el-button v-if="CLOSABLE.includes(row.status)" link type="danger" @click="handleClose(row)">
              关闭
            </el-button>
            <el-button v-if="DUPLICABLE.includes(row.status)" link type="primary" @click="handleDuplicate(row)">
              复制再发布
            </el-button>
            <el-button v-if="RENEWABLE.includes(row.status)" link type="success" @click="handleRenew(row)">
              续期
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="还没有发布过信息">
            <el-button type="primary" @click="router.push('/items/new')">去发布</el-button>
          </el-empty>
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
.my-items {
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
}

.thumb {
  width: 56px;
  height: 56px;
  border-radius: 8px;
  overflow: hidden;
}

.sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
