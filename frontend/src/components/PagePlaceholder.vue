<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  features: { type: Array, default: () => [] }
})
</script>

<template>
  <el-card shadow="never">
    <template #header>
      <div class="placeholder__header">
        <span>{{ title }}</span>
        <el-tag type="info" size="small" effect="plain">待实现</el-tag>
      </div>
    </template>

    <p v-if="description" class="placeholder__desc">{{ description }}</p>

    <ul v-if="features.length" class="placeholder__list">
      <li v-for="item in features" :key="item">{{ item }}</li>
    </ul>

    <p v-else class="placeholder__desc">页面路由与权限已就绪，业务功能将在后续任务中补齐。</p>
  </el-card>
</template>

<style scoped>
.placeholder__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.placeholder__desc {
  margin: 0 0 12px;
  color: var(--el-text-color-regular);
}

.placeholder__list {
  margin: 0;
  padding-left: 20px;
  line-height: 2;
  color: var(--el-text-color-regular);
}
</style>
