<script setup>
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { useAppStore } from '@/stores/app'
import { useBackendStore } from '@/stores/backend'

const app = useAppStore()
const backend = useBackendStore()
const { status, info, loading } = storeToRefs(backend)

const text = computed(() => {
  if (status.value === 'up') return `后端已连接（${app.backendLabel}）`
  if (status.value === 'down') return '后端未连接'
  return '正在检测后端连接…'
})

const tagType = computed(() => {
  if (status.value === 'up') return 'success'
  if (status.value === 'down') return 'danger'
  return 'info'
})
</script>

<template>
  <el-card class="backend-status" shadow="never">
    <div class="backend-status__row">
      <span class="backend-status__label">连接状态</span>
      <el-tag :type="tagType" size="large" effect="dark" round>{{ text }}</el-tag>
    </div>

    <el-descriptions v-if="status === 'up'" :column="2" size="small" class="backend-status__meta">
      <el-descriptions-item label="服务状态">{{ info?.status }}</el-descriptions-item>
      <el-descriptions-item label="服务时间">{{ info?.time }}</el-descriptions-item>
    </el-descriptions>

    <el-alert
      v-else-if="status === 'down'"
      type="error"
      :closable="false"
      show-icon
      title="后端未连接"
      description="请确认后端已在 8080 端口启动，然后点击下方按钮重试。"
    />

    <div class="backend-status__actions">
      <el-button type="primary" :loading="loading" @click="backend.check()">重新检测</el-button>
      <span class="backend-status__hint">请求地址：<code>/api/health</code>（由 Vite 代理到 8080）</span>
    </div>
  </el-card>
</template>

<style scoped>
.backend-status__row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.backend-status__label {
  color: var(--el-text-color-secondary);
  font-size: 14px;
}

.backend-status__meta {
  margin-top: 16px;
}

.backend-status__actions {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.backend-status__hint {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
