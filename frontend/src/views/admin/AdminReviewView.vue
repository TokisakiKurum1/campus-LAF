<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { approveItem, listPendingReviews, rejectItem, takedownItem } from '@/api/admin'
import { fetchAiCheck } from '@/api/ai'
import StatusTag from '@/components/StatusTag.vue'
import { formatDateTime, typeLabel } from '@/utils/format'

const router = useRouter()

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, keyword: '' })

const rejectDialog = ref(false)
const rejectTarget = ref(null)
const rejectReason = ref('')

const takedownDialog = ref(false)
const takedownForm = reactive({ itemId: '', reason: '' })

/** AI 预检：只读建议，通过/驳回仍需人工点按钮 */
const aiDialog = ref(false)
const aiLoading = ref(false)
const aiCheck = ref(null)
const aiTarget = ref(null)

const RISK_META = {
  HIGH: { label: '高风险', type: 'danger' },
  MEDIUM: { label: '中风险', type: 'warning' },
  LOW: { label: '低风险', type: 'success' }
}

const ACTION_LABELS = {
  APPROVE: '建议通过',
  REVIEW: '建议人工复核',
  REJECT: '建议驳回'
}

async function openAiCheck(row) {
  aiTarget.value = row
  aiCheck.value = null
  aiDialog.value = true
  aiLoading.value = true
  try {
    aiCheck.value = await fetchAiCheck(row.id)
  } finally {
    aiLoading.value = false
  }
}

async function fetchData() {
  loading.value = true
  try {
    const data = await listPendingReviews({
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

async function handleApprove(row) {
  await approveItem(row.id)
  ElMessage.success('已通过审核，信息已公开')
  fetchData()
}

function openReject(row) {
  rejectTarget.value = row
  rejectReason.value = ''
  rejectDialog.value = true
}

async function submitReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('驳回原因不能为空')
    return
  }
  await rejectItem(rejectTarget.value.id, rejectReason.value.trim())
  ElMessage.success('已驳回，申请人可修改后重新提交')
  rejectDialog.value = false
  fetchData()
}

function openTakedown() {
  takedownForm.itemId = ''
  takedownForm.reason = ''
  takedownDialog.value = true
}

async function submitTakedown() {
  if (!takedownForm.itemId) {
    ElMessage.warning('请填写信息编号')
    return
  }
  if (!takedownForm.reason.trim()) {
    ElMessage.warning('下架原因不能为空')
    return
  }
  await takedownItem(Number(takedownForm.itemId), takedownForm.reason.trim())
  ElMessage.success('已下架，相关待处理认领申请已失效')
  takedownDialog.value = false
  fetchData()
}

function changePage(page) {
  query.page = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="review">
    <div class="head">
      <div>
        <h2>信息审核</h2>
        <p class="head__tip">
          先审后发：所有发布（含寻物启事）都要通过审核才会公开。驳回必须填写原因，会展示给发布者。
        </p>
      </div>
      <el-button type="danger" plain @click="openTakedown">按编号下架</el-button>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="按标题或描述搜索待审信息"
          clearable
          class="toolbar__search"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button type="primary" @click="search">搜索</el-button>
        <el-tag type="warning" effect="plain">待审核 {{ total }} 条</el-tag>
      </div>

      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column label="标题" min-width="220">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="router.push(`/items/${row.id}`)">
              {{ row.title }}
            </el-link>
          </template>
        </el-table-column>

        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag :type="row.type === 'LOST' ? 'warning' : 'success'" effect="plain" size="small">
              {{ typeLabel(row.type) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :status="row.status" /></template>
        </el-table-column>

        <el-table-column prop="description" label="描述" min-width="240" show-overflow-tooltip />

        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="handleApprove(row)">通过</el-button>
            <el-button link type="danger" @click="openReject(row)">驳回</el-button>
            <el-button link type="primary" @click="openAiCheck(row)">AI 预检</el-button>
            <el-button link type="primary" @click="router.push(`/items/${row.id}`)">详情</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="队列已清空，暂无待审信息" />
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

    <el-dialog v-model="rejectDialog" title="驳回信息" width="460px">
      <p class="dialog__tip">驳回原因会展示给发布者，请写清楚需要修改什么。</p>
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="例如：描述过于笼统，请补充物品特征；联系方式无效"
      />
      <template #footer>
        <el-button @click="rejectDialog = false">取消</el-button>
        <el-button type="danger" @click="submitReject">确认驳回</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="aiDialog" title="AI 审核预检" width="520px">
      <div v-loading="aiLoading" class="ai">
        <p class="dialog__tip">
          AI 只给参考意见，是否通过仍由你决定；规则命中不依赖模型，始终可用。
        </p>
        <template v-if="aiCheck">
          <div class="ai__row">
            <span class="ai__label">信息</span>
            <el-link type="primary" :underline="false" @click="router.push(`/items/${aiTarget.id}`)">
              {{ aiTarget?.title }}
            </el-link>
          </div>
          <div class="ai__row">
            <span class="ai__label">风险等级</span>
            <el-tag :type="RISK_META[aiCheck.riskLevel]?.type || 'info'" effect="plain">
              {{ RISK_META[aiCheck.riskLevel]?.label || aiCheck.riskLevel }}
            </el-tag>
            <el-tag type="info" effect="plain">
              {{ ACTION_LABELS[aiCheck.suggestedAction] || aiCheck.suggestedAction }}
            </el-tag>
            <el-tag v-if="!aiCheck.available" type="info" effect="plain">规则判断</el-tag>
          </div>
          <div v-if="aiCheck.ruleHits?.length" class="ai__row">
            <span class="ai__label">规则命中</span>
            <el-tag v-for="hit in aiCheck.ruleHits" :key="hit" type="warning" effect="plain" size="small">
              {{ hit }}
            </el-tag>
          </div>
          <div v-if="aiCheck.advice" class="ai__advice">{{ aiCheck.advice }}</div>
          <ul v-if="aiCheck.reasons?.length" class="ai__reasons">
            <li v-for="reason in aiCheck.reasons" :key="reason">{{ reason }}</li>
          </ul>
        </template>
      </div>
      <template #footer>
        <el-button @click="aiDialog = false">关闭</el-button>
        <el-button type="success" @click="handleApprove(aiTarget); aiDialog = false">直接通过</el-button>
        <el-button type="danger" @click="openReject(aiTarget); aiDialog = false">驳回</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="takedownDialog" title="违规下架" width="460px">
      <p class="dialog__tip">
        下架适用于已公开或认领中的信息。下架后该信息不再对外可见，其待处理认领申请会失效。
      </p>
      <el-form label-width="80px">
        <el-form-item label="信息编号">
          <el-input v-model="takedownForm.itemId" placeholder="从详情页地址栏获取数字编号" />
        </el-form-item>
        <el-form-item label="下架原因">
          <el-input v-model="takedownForm.reason" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="takedownDialog = false">取消</el-button>
        <el-button type="danger" @click="submitTakedown">确认下架</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.review {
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

.dialog__tip {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.ai {
  min-height: 120px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.ai__row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 14px;
}

.ai__label {
  width: 64px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.ai__advice {
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--el-fill-color-light);
  font-size: 13px;
  line-height: 1.7;
}

.ai__reasons {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}
</style>
