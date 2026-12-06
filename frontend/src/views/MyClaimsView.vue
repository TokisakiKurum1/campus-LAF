<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  acceptClaim,
  cancelClaim,
  confirmClaim,
  createReview,
  getHandover,
  listHandoverHistory,
  listMyClaims,
  rejectClaim,
  saveHandover,
  withdrawClaim
} from '@/api/claims'
import StatusTag from '@/components/StatusTag.vue'
import { formatDateTime } from '@/utils/format'

const router = useRouter()

const tab = ref('buyer') // buyer = 我发起的，seller = 别人对我的发布发起的
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10 })

const rejectDialog = ref(false)
const rejectTarget = ref(null)
const rejectReason = ref('')

const reviewDialog = ref(false)
const reviewTarget = ref(null)
const reviewForm = reactive({ rating: 5, content: '' })

/* 交接表单（S-08）：双方都可填写，每次保存都会留下历史版本 */
const handoverDialog = ref(false)
const handoverTarget = ref(null)
const handoverLoading = ref(false)
const handoverInfo = ref(null)
const handoverHistory = ref([])
const handoverForm = reactive({ handoverTime: '', place: '', note: '' })

const tabTip = computed(() =>
  tab.value === 'buyer'
    ? '你申请认领的记录：发布者接受后进入交接，双方各自确认完成。'
    : '别人对你发布的信息提出的认领申请：接受其中一条后，其余申请会自动取消。'
)

async function fetchData() {
  loading.value = true
  try {
    const data = await listMyClaims({ role: tab.value, page: query.page, pageSize: query.pageSize })
    rows.value = data?.content ?? []
    total.value = data?.totalElements ?? 0
  } finally {
    loading.value = false
  }
}

function switchTab(name) {
  query.page = 1
  fetchData()
}

async function run(action, successText) {
  await action()
  ElMessage.success(successText)
  fetchData()
}

function confirmAccept(row) {
  ElMessageBox.confirm('接受这条认领申请后，同一信息的其余申请会自动取消，确认？', '接受认领', {
    type: 'warning'
  }).then(() => run(() => acceptClaim(row.id), '已接受该认领申请'))
}

function openReject(row) {
  rejectTarget.value = row
  rejectReason.value = ''
  rejectDialog.value = true
}

async function submitReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写拒绝原因')
    return
  }
  await rejectClaim(rejectTarget.value.id, rejectReason.value.trim())
  ElMessage.success('已拒绝该申请')
  rejectDialog.value = false
  fetchData()
}

function confirmWithdraw(row) {
  ElMessageBox.confirm('撤回后该申请失效，可以稍后重新申请。确认撤回？', '撤回申请', {
    type: 'warning'
  }).then(() => run(() => withdrawClaim(row.id), '已撤回申请'))
}

function confirmCancel(row) {
  ElMessageBox.prompt('取消交接会释放信息，请填写原因（可留空）', '取消交接', {
    inputPlaceholder: '例如：双方约定改天再交接',
    confirmButtonText: '确认取消',
    cancelButtonText: '再想想'
  })
    .then(({ value }) => run(() => cancelClaim(row.id, value), '已取消本次交接'))
    .catch(() => {})
}

function confirmDone(row) {
  ElMessageBox.confirm('确认已经完成交接？双方都确认后认领单才会变为已完成。', '确认完成', {
    type: 'success'
  }).then(() => run(() => confirmClaim(row.id), '已确认，等待对方确认'))
}

function openReview(row) {
  reviewTarget.value = row
  reviewForm.rating = 5
  reviewForm.content = ''
  reviewDialog.value = true
}

async function submitReview() {
  await createReview(reviewTarget.value.id, {
    rating: reviewForm.rating,
    content: reviewForm.content.trim() || null
  })
  ElMessage.success('评价已提交')
  reviewDialog.value = false
  fetchData()
}

async function openHandover(row) {
  handoverTarget.value = row
  handoverDialog.value = true
  handoverLoading.value = true
  try {
    const [current, history] = await Promise.all([
      getHandover(row.id),
      listHandoverHistory(row.id)
    ])
    handoverInfo.value = current
    handoverHistory.value = Array.isArray(history) ? history : []
    handoverForm.handoverTime = current?.handoverTime ?? ''
    handoverForm.place = current?.place ?? ''
    handoverForm.note = current?.note ?? ''
  } finally {
    handoverLoading.value = false
  }
}

async function submitHandover() {
  if (!handoverForm.handoverTime) {
    ElMessage.warning('请选择交接时间')
    return
  }
  if (!handoverForm.place.trim()) {
    ElMessage.warning('请填写交接地点')
    return
  }
  await saveHandover(handoverTarget.value.id, {
    handoverTime: handoverForm.handoverTime,
    place: handoverForm.place.trim(),
    note: handoverForm.note.trim() || null
  })
  ElMessage.success('交接约定已保存')
  handoverDialog.value = false
  fetchData()
}

/** 我对这条申请的确认状态（买家视角） */
function claimantConfirmed(row) {
  return Boolean(row.claimantConfirmedAt)
}

/** 发布者对该申请的确认状态（卖家视角） */
function publisherConfirmed(row) {
  return Boolean(row.publisherConfirmedAt)
}

function changePage(page) {
  query.page = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="claims">
    <div class="head">
      <div>
        <h2>我的认领</h2>
        <p class="head__tip">{{ tabTip }}</p>
      </div>
    </div>

    <el-card shadow="never">
      <el-tabs v-model="tab" @tab-change="switchTab">
        <el-tab-pane label="我发起的认领" name="buyer" />
        <el-tab-pane label="别人申请我的发布" name="seller" />
      </el-tabs>

      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column label="信息" min-width="140">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="router.push(`/items/${row.itemId}`)">
              信息 #{{ row.itemId }}
            </el-link>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :status="row.status" kind="claim" /></template>
        </el-table-column>

        <el-table-column prop="featureDesc" label="认领说明" min-width="220" show-overflow-tooltip />

        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <!-- 买家视角 -->
            <template v-if="tab === 'buyer'">
              <el-button v-if="row.status === 'PENDING'" link type="warning" @click="confirmWithdraw(row)">
                撤回
              </el-button>
              <el-button v-if="row.status === 'ACCEPTED'" link type="primary" @click="openHandover(row)">
                交接约定
              </el-button>
              <el-button
                v-if="row.status === 'ACCEPTED' && !claimantConfirmed(row)"
                link
                type="primary"
                @click="confirmDone(row)"
              >
                确认完成
              </el-button>
              <el-button v-if="row.status === 'ACCEPTED'" link type="danger" @click="confirmCancel(row)">
                取消
              </el-button>
              <el-button v-if="row.status === 'COMPLETED'" link type="success" @click="openReview(row)">
                评价
              </el-button>
            </template>

            <!-- 发布者视角 -->
            <template v-else>
              <el-button v-if="row.status === 'PENDING'" link type="success" @click="confirmAccept(row)">
                接受
              </el-button>
              <el-button v-if="row.status === 'PENDING'" link type="danger" @click="openReject(row)">
                拒绝
              </el-button>
              <el-button v-if="row.status === 'ACCEPTED'" link type="primary" @click="openHandover(row)">
                交接约定
              </el-button>
              <el-button
                v-if="row.status === 'ACCEPTED' && !publisherConfirmed(row)"
                link
                type="primary"
                @click="confirmDone(row)"
              >
                确认完成
              </el-button>
              <el-button v-if="row.status === 'ACCEPTED'" link type="danger" @click="confirmCancel(row)">
                取消
              </el-button>
            </template>

            <span v-if="row.status === 'CANCELLED' && row.cancelReason" class="reason">
              {{ row.cancelReason }}
            </span>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty :description="tab === 'buyer' ? '还没有发起过认领' : '还没有人申请认领你的发布'" />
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

    <el-dialog v-model="rejectDialog" title="拒绝认领申请" width="460px">
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="请说明拒绝原因，会展示给申请人"
      />
      <template #footer>
        <el-button @click="rejectDialog = false">取消</el-button>
        <el-button type="danger" @click="submitReject">确认拒绝</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="reviewDialog" title="评价本次交接" width="460px">
      <p class="review__tip">评价对象是本次交接的发布者，每条认领单只能评价一次。</p>
      <el-rate v-model="reviewForm.rating" show-score :max="5" />
      <el-input
        v-model="reviewForm.content"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="说说这次交接的体验（可不填）"
        class="review__input"
      />
      <template #footer>
        <el-button @click="reviewDialog = false">取消</el-button>
        <el-button type="primary" @click="submitReview">提交评价</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="handoverDialog" title="交接约定" width="560px">
      <div v-loading="handoverLoading">
        <p class="handover__tip">
          双方都可以填写和修改；每次保存都会保留一个历史版本，之后能查到是谁改了时间或地点。
        </p>
        <p v-if="handoverInfo?.filled" class="handover__current">
          当前约定由 <strong>{{ handoverInfo.updatedByNickname || '对方' }}</strong> 于
          {{ formatDateTime(handoverInfo.updatedAt) }} 更新。
        </p>

        <el-form label-width="88px">
          <el-form-item label="交接时间" required>
            <el-date-picker
              v-model="handoverForm.handoverTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="选择日期时间"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="交接地点" required>
            <el-input
              v-model="handoverForm.place"
              maxlength="120"
              show-word-limit
              placeholder="例如：图书馆一楼服务台"
            />
          </el-form-item>
          <el-form-item label="备注">
            <el-input
              v-model="handoverForm.note"
              type="textarea"
              :rows="2"
              maxlength="500"
              show-word-limit
              placeholder="例如：带上学生证，找穿红马甲的志愿者"
            />
          </el-form-item>
        </el-form>

        <div v-if="handoverHistory.length" class="handover__history">
          <div class="handover__history-title">历史版本（共 {{ handoverHistory.length }} 次）</div>
          <el-timeline>
            <el-timeline-item
              v-for="item in handoverHistory"
              :key="item.id"
              :timestamp="formatDateTime(item.createdAt)"
              placement="top"
            >
              <div class="handover__rev">
                <span class="handover__rev-no">#{{ item.revisionNo }}</span>
                <span class="handover__rev-by">{{ item.editedByNickname || '未知用户' }}</span>
              </div>
              <div class="handover__rev-text">{{ item.handoverTime }} · {{ item.place }}</div>
              <div v-if="item.note" class="handover__rev-note">{{ item.note }}</div>
            </el-timeline-item>
          </el-timeline>
        </div>
      </div>
      <template #footer>
        <el-button @click="handoverDialog = false">关闭</el-button>
        <el-button type="primary" @click="submitHandover">保存约定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.claims {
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

.reason {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.review__tip {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.review__input {
  margin-top: 12px;
}

.handover__tip {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}

.handover__current {
  margin: 0 0 12px;
  padding: 8px 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color-light);
  border-radius: 6px;
}

.handover__history {
  margin-top: 8px;
  padding-top: 12px;
  border-top: 1px dashed var(--el-border-color);
}

.handover__history-title {
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.handover__rev {
  display: flex;
  align-items: center;
  gap: 8px;
}

.handover__rev-no {
  font-size: 12px;
  color: var(--el-color-primary);
}

.handover__rev-by {
  font-size: 13px;
  font-weight: 600;
}

.handover__rev-text {
  margin-top: 2px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.handover__rev-note {
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
