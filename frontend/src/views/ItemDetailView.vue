<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getItem } from '@/api/items'
import { createClaim, listUserReviews } from '@/api/claims'
import { fetchSimilarItems } from '@/api/ai'
import { useDictStore } from '@/stores/dict'
import { useAuthStore } from '@/stores/auth'
import StatusTag from '@/components/StatusTag.vue'
import ItemImage from '@/components/ItemImage.vue'
import { formatDateTime, typeLabel } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const dict = useDictStore()
const auth = useAuthStore()

const loading = ref(false)
const item = ref(null)
const notFound = ref(false)

const reviews = ref([])
const reviewTotal = ref(0)
const reviewLoading = ref(false)

/** AI 撮合结果：只展示公开信息，没有匹配就不显示整块 */
const similar = ref([])
const similarLoading = ref(false)

const claimDialog = ref(false)
const claimForm = reactive({ featureDesc: '' })
const claimSubmitting = ref(false)

const isOwner = computed(() => item.value && auth.user && item.value.publisherId === auth.user.id)
const canClaim = computed(
  () => item.value && item.value.status === 'PUBLISHED' && !isOwner.value && auth.role === 'STUDENT'
)

/** 图片按发布顺序展示，第一张是列表缩略图，详情里默认选中的也是第一张 */
const images = computed(() => item.value?.images ?? [])
const activeIndex = ref(0)
const activeImage = computed(() => images.value[activeIndex.value] ?? '')

async function fetchDetail() {
  loading.value = true
  notFound.value = false
  try {
    item.value = await getItem(route.params.id)
    activeIndex.value = 0
    fetchReviews()
    fetchSimilar()
  } catch {
    notFound.value = true
  } finally {
    loading.value = false
  }
}

async function fetchReviews() {
  if (!item.value?.publisherId) return
  reviewLoading.value = true
  try {
    const data = await listUserReviews(item.value.publisherId, { page: 1, pageSize: 5 })
    reviews.value = data?.content ?? []
    reviewTotal.value = data?.totalElements ?? 0
  } finally {
    reviewLoading.value = false
  }
}

async function fetchSimilar() {
  similarLoading.value = true
  try {
    similar.value = (await fetchSimilarItems(route.params.id)) ?? []
  } finally {
    similarLoading.value = false
  }
}

function openClaim() {
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  claimForm.featureDesc = ''
  claimDialog.value = true
}

async function submitClaim() {
  if (!claimForm.featureDesc.trim()) {
    ElMessage.warning('请填写物品的独有特征，便于发布者核验')
    return
  }
  claimSubmitting.value = true
  try {
    await createClaim(item.value.id, { featureDesc: claimForm.featureDesc.trim() })
    ElMessage.success('认领申请已提交，等待发布者确认')
    claimDialog.value = false
    fetchDetail()
  } finally {
    claimSubmitting.value = false
  }
}

onMounted(async () => {
  await dict.load()
  fetchDetail()
})
</script>

<template>
  <div v-loading="loading" class="detail">
    <el-result
      v-if="notFound"
      icon="warning"
      title="信息不存在或已下架"
      sub-title="它可能已被发布者关闭、被管理员下架，或还没通过审核。"
    >
      <template #extra>
        <el-button type="primary" @click="router.push('/')">返回列表</el-button>
      </template>
    </el-result>

    <template v-else-if="item">
      <el-page-header content="失物信息详情" @back="router.back()" />

      <el-card shadow="never" class="panel">
        <div class="panel__head">
          <div>
            <div class="tags">
              <el-tag :type="item.type === 'LOST' ? 'warning' : 'success'" effect="plain">
                {{ typeLabel(item.type) }}
              </el-tag>
              <StatusTag :status="item.status" />
              <el-tag type="info" effect="plain">{{ dict.categoryName(item.categoryId) }}</el-tag>
            </div>
            <h2 class="title">{{ item.title }}</h2>
          </div>
          <div class="actions">
            <el-button v-if="canClaim" type="primary" @click="openClaim">申请认领</el-button>
            <template v-if="isOwner">
              <el-button @click="router.push(`/items/${item.id}/edit`)">编辑</el-button>
              <el-button @click="router.push('/my/items')">管理我的发布</el-button>
            </template>
          </div>
        </div>

        <div class="gallery">
          <ItemImage
            class="gallery__main"
            :src="activeImage"
            :alt="item.title"
            ratio="16 / 9"
            fit="contain"
            :icon="item.type === 'LOST' ? '🔍' : '🎁'"
            placeholder="发布者没有上传图片"
          />
          <div v-if="images.length > 1" class="gallery__thumbs">
            <button
              v-for="(image, index) in images"
              :key="image"
              type="button"
              class="gallery__thumb"
              :class="{ 'is-active': index === activeIndex }"
              :aria-label="`查看第 ${index + 1} 张图片`"
              @click="activeIndex = index"
            >
              <img :src="image" :alt="`${item.title} 图片 ${index + 1}`" loading="lazy" />
            </button>
            <span class="gallery__hint">{{ activeIndex + 1 }} / {{ images.length }}</span>
          </div>
        </div>

        <el-descriptions :column="2" border class="desc">
          <el-descriptions-item label="物品分类">
            {{ dict.categoryName(item.categoryId) }}
          </el-descriptions-item>
          <el-descriptions-item label="发生地点">
            {{ dict.locationName(item.locationId) }}
          </el-descriptions-item>
          <el-descriptions-item label="发生时间">
            {{ formatDateTime(item.eventTime) }}
          </el-descriptions-item>
          <el-descriptions-item label="发布时间">
            {{ formatDateTime(item.createdAt) }}
          </el-descriptions-item>
          <el-descriptions-item label="联系人">{{ item.contactName }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">
            {{ item.contactPhone }}
            <span v-if="!isOwner" class="hint">（仅展示脱敏号码，认领被接受后双方可见完整号码）</span>
          </el-descriptions-item>
        </el-descriptions>

        <div class="body">
          <h3>详细描述</h3>
          <p class="body__text">{{ item.description }}</p>
        </div>
      </el-card>

      <el-card v-if="similar.length" v-loading="similarLoading" shadow="never" class="panel">
        <template #header>
          <div class="panel__header">
            <span>可能相关的信息</span>
            <span class="panel__count">AI 按文字与分类地点相似度推荐，仅供参考</span>
          </div>
        </template>

        <div class="similar">
          <div
            v-for="entry in similar"
            :key="entry.itemId"
            class="similar__item"
            @click="router.push(`/items/${entry.itemId}`)"
          >
            <div class="similar__head">
              <el-tag :type="entry.type === 'LOST' ? 'warning' : 'success'" effect="plain" size="small">
                {{ typeLabel(entry.type) }}
              </el-tag>
              <span class="similar__title">{{ entry.title }}</span>
              <el-tag type="info" effect="plain" size="small">相似度 {{ entry.score }}</el-tag>
            </div>
            <p v-if="entry.reason" class="similar__reason">{{ entry.reason }}</p>
          </div>
        </div>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>
          <div class="panel__header">
            <span>发布者收到的评价</span>
            <span class="panel__count">共 {{ reviewTotal }} 条</span>
          </div>
        </template>

        <div v-loading="reviewLoading">
          <el-empty v-if="!reviews.length" description="还没有评价" :image-size="80" />
          <div v-for="review in reviews" :key="review.id" class="review">
            <div class="review__head">
              <el-rate :model-value="review.rating" disabled size="small" />
              <span class="review__who">{{ review.reviewerNickname }}</span>
              <span class="review__time">{{ formatDateTime(review.createdAt) }}</span>
            </div>
            <p class="review__content">{{ review.content || '（未填写内容）' }}</p>
          </div>
        </div>
      </el-card>
    </template>

    <el-dialog v-model="claimDialog" title="申请认领" width="480px">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="请描述只有失主/拾主才知道的细节，例如颜色、划痕、密码锁尾号。"
        class="dialog__tip"
      />
      <el-input
        v-model="claimForm.featureDesc"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        placeholder="例如：黑色雨伞，伞柄有一道白色划痕，伞套内侧写了名字"
      />
      <template #footer>
        <el-button @click="claimDialog = false">取消</el-button>
        <el-button type="primary" :loading="claimSubmitting" @click="submitClaim">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel__head {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
  margin-bottom: 16px;
}

.tags {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.title {
  margin: 0;
  font-size: 22px;
  color: var(--el-text-color-primary);
}

.actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.body h3 {
  margin: 18px 0 8px;
  font-size: 15px;
}

.gallery {
  margin-bottom: 18px;
}

.gallery__main {
  border-radius: 12px;
  border: 1px solid var(--el-border-color-lighter);
  max-height: 460px;
}

.gallery__thumbs {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
  flex-wrap: wrap;
}

.gallery__thumb {
  width: 64px;
  height: 64px;
  padding: 0;
  overflow: hidden;
  border-radius: 8px;
  border: 2px solid transparent;
  background: #f5f7fa;
  cursor: pointer;
  transition: border-color 0.15s ease;
}

.gallery__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.gallery__thumb.is-active {
  border-color: var(--el-color-primary);
}

.gallery__hint {
  margin-left: auto;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.body__text {
  margin: 0;
  white-space: pre-wrap;
  line-height: 1.75;
  color: var(--el-text-color-regular);
}

.hint {
  margin-left: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.panel__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.panel__count {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.review {
  padding: 12px 0;
  border-bottom: 1px dashed var(--el-border-color-lighter);
}

.review:last-child {
  border-bottom: none;
}

.review__head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.review__who {
  font-size: 13px;
  color: var(--el-text-color-primary);
}

.review__time {
  margin-left: auto;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.review__content {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--el-text-color-regular);
  line-height: 1.6;
}

.dialog__tip {
  margin-bottom: 12px;
}

.similar {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.similar__item {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--el-border-color-lighter);
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.similar__item:hover {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.similar__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.similar__title {
  font-size: 14px;
  font-weight: 600;
}

.similar__head :deep(.el-tag:last-child) {
  margin-left: auto;
}

.similar__reason {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
