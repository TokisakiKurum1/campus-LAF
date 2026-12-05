<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchHelp } from '@/api/help'

/**
 * 帮助中心：内容全部来自后端 /api/help（section 分组），
 * 页面只负责排版，不在前端硬编码流程文字，避免与后台维护的版本不一致。
 */
const router = useRouter()
const loading = ref(false)
const sections = ref([])

const ICONS = {
  PICKUP_FLOW: '🧭',
  LOCATION: '📍',
  HOURS: '🕒',
  FAQ: '💬'
}

async function load() {
  loading.value = true
  try {
    const data = await fetchHelp()
    sections.value = data?.sections ?? []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="help">
    <div class="head">
      <div>
        <h2>帮助中心</h2>
        <p class="head__tip">取件流程、地点、开放时间与常见问题；遇到异常请先看这里，再联系管理员。</p>
      </div>
      <el-button @click="router.push('/')">返回首页</el-button>
    </div>

    <div v-loading="loading" class="sections">
      <el-empty v-if="!loading && !sections.length" description="帮助内容暂未配置" />

      <el-card v-for="section in sections" :key="section.section" shadow="never" class="section">
        <template #header>
          <div class="section__title">
            <span class="section__icon">{{ ICONS[section.section] || '📘' }}</span>
            <span>{{ section.title }}</span>
          </div>
        </template>
        <p class="section__body">{{ section.body }}</p>
      </el-card>
    </div>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="认领被接受后才会看到对方的完整联系方式；其余场景一律脱敏，避免号码被批量收集。"
    />
  </div>
</template>

<style scoped>
.help {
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

.sections {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.section__title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}

.section__icon {
  font-size: 18px;
}

.section__body {
  margin: 0;
  line-height: 1.9;
  color: var(--el-text-color-regular);
  white-space: pre-line;
}
</style>
