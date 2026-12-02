<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listItems } from '@/api/items'
import { useDictStore } from '@/stores/dict'
import { useAuthStore } from '@/stores/auth'
import StatusTag from '@/components/StatusTag.vue'
import { ITEM_TYPES, formatDateTime, fromNow, typeLabel } from '@/utils/format'

const router = useRouter()
const dict = useDictStore()
const auth = useAuthStore()

const loading = ref(false)
const items = ref([])
const total = ref(0)

const query = reactive({
  keyword: '',
  categoryId: null,
  type: '',
  page: 1,
  pageSize: 12
})

/** 首页只展示"寻物/招领"两类入口卡片，具体筛选交给下方条件 */
const stats = computed(() => {
  const lost = items.value.filter((item) => item.type === 'LOST').length
  return {
    lost,
    found: items.value.length - lost,
    total: total.value
  }
})

async function fetchItems() {
  loading.value = true
  try {
    const data = await listItems({
      page: query.page,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      categoryId: query.categoryId || undefined,
      sort: 'latest'
    })
    items.value = data?.content ?? []
    total.value = data?.totalElements ?? 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  fetchItems()
}

function reset() {
  query.keyword = ''
  query.categoryId = null
  query.type = ''
  query.page = 1
  fetchItems()
}

function changePage(page) {
  query.page = page
  fetchItems()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

onMounted(async () => {
  await dict.load()
  fetchItems()
})
</script>

<template>
  <div class="home">
    <section class="hero">
      <div class="hero__text">
        <h1>校园失物招领</h1>
        <p>丢了东西别着急，捡到东西别沉默。发布一条信息，让失主与拾主尽快相遇。</p>
        <div class="hero__actions">
          <el-button type="primary" size="large" @click="router.push('/items/new')">
            发布失物信息
          </el-button>
          <el-button size="large" @click="router.push('/my/claims')">查看我的认领</el-button>
        </div>
      </div>
      <div class="hero__stats">
        <div class="stat">
          <span class="stat__num">{{ stats.total }}</span>
          <span class="stat__label">条公开信息</span>
        </div>
        <div class="stat">
          <span class="stat__num">{{ stats.lost }}</span>
          <span class="stat__label">寻物启事</span>
        </div>
        <div class="stat">
          <span class="stat__num">{{ stats.found }}</span>
          <span class="stat__label">失物招领</span>
        </div>
      </div>
    </section>

    <el-card shadow="never" class="filter">
      <div class="filter__row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索标题或描述，例如：校园卡、耳机"
          clearable
          class="filter__search"
          @keyup.enter="search"
          @clear="search"
        />
        <el-select
          v-model="query.categoryId"
          placeholder="全部分类"
          clearable
          class="filter__select"
          @change="search"
        >
          <el-option v-for="item in dict.categories" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-button type="primary" @click="search">搜索</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </el-card>

    <div v-loading="loading" class="list">
      <el-empty v-if="!loading && !items.length" description="暂时没有符合条件的信息">
        <el-button type="primary" @click="router.push('/items/new')">发布第一条</el-button>
      </el-empty>

      <div v-else class="grid">
        <el-card
          v-for="item in items"
          :key="item.id"
          shadow="hover"
          class="card"
          @click="router.push(`/items/${item.id}`)"
        >
          <div class="card__top">
            <el-tag :type="item.type === 'LOST' ? 'warning' : 'success'" effect="plain" size="small">
              {{ typeLabel(item.type) }}
            </el-tag>
            <StatusTag :status="item.status" />
          </div>

          <h3 class="card__title">{{ item.title }}</h3>
          <p class="card__desc">{{ item.description }}</p>

          <div class="card__meta">
            <span>📍 {{ dict.categoryName(item.categoryId) }}</span>
            <span>🕒 {{ formatDateTime(item.eventTime) }}</span>
          </div>

          <div class="card__foot">
            <span class="card__time">{{ fromNow(item.createdAt) }}</span>
            <span class="card__link">查看详情 →</span>
          </div>
        </el-card>
      </div>
    </div>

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

    <el-alert
      v-if="!auth.isLoggedIn"
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="登录后可以发布信息、发起认领；联系方式仅在认领被接受后对双方可见。"
    />
  </div>
</template>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.hero {
  display: flex;
  justify-content: space-between;
  gap: 24px;
  padding: 28px;
  border-radius: 16px;
  background: linear-gradient(120deg, #eef4ff 0%, #f7fbff 55%, #ffffff 100%);
  border: 1px solid var(--el-border-color-lighter);
}

.hero__text h1 {
  margin: 0 0 8px;
  font-size: 28px;
  color: var(--el-text-color-primary);
}

.hero__text p {
  margin: 0 0 18px;
  max-width: 520px;
  color: var(--el-text-color-regular);
  line-height: 1.7;
}

.hero__actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.hero__stats {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 8px 4px;
}

.stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  min-width: 76px;
}

.stat__num {
  font-size: 26px;
  font-weight: 600;
  color: var(--el-color-primary);
}

.stat__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.filter__row {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.filter__search {
  flex: 1 1 280px;
}

.filter__select {
  width: 180px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}

.card {
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}

.card:hover {
  transform: translateY(-2px);
}

.card__top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}

.card__title {
  margin: 0 0 6px;
  font-size: 16px;
  color: var(--el-text-color-primary);
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card__desc {
  margin: 0 0 12px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 42px;
}

.card__meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.card__foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 14px;
  padding-top: 10px;
  border-top: 1px dashed var(--el-border-color-lighter);
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.card__link {
  color: var(--el-color-primary);
}

.pager {
  display: flex;
  justify-content: center;
}

.tip {
  margin-top: 4px;
}
</style>
