<script setup>
import { onMounted } from 'vue'
import BackendStatus from '@/components/BackendStatus.vue'
import { useBackendStore } from '@/stores/backend'

const backend = useBackendStore()

onMounted(() => {
  backend.check()
})
</script>

<template>
  <div class="home">
    <section class="home__hero">
      <h1>校园失物招领</h1>
      <p>发布寻物启事与失物招领，让丢的东西更快回家。</p>
      <p class="home__flow">发布 → 匹配 → 认领 → 交接 → 关闭</p>
    </section>

    <BackendStatus />

    <el-card shadow="never" class="home__placeholder">
      <template #header>接下来要做的</template>
      <ul>
        <li>登录与学校统一认证（S-01）</li>
        <li>失物信息列表、筛选与详情（G-01 ~ G-04）</li>
        <li>发布 / 编辑 / 关闭（S-02 ~ S-05）</li>
        <li>认领申请与交接确认（S-06 ~ S-09）</li>
      </ul>
      <p class="home__tip">当前仅为骨架页，业务页面按 docs/05-接口清单.md 逐步补齐。</p>
    </el-card>
  </div>
</template>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.home__hero h1 {
  margin: 0 0 8px;
  font-size: 28px;
}

.home__hero p {
  margin: 4px 0;
  color: var(--el-text-color-regular);
}

.home__flow {
  font-family: var(--el-font-family-mono, monospace);
  color: var(--el-color-primary) !important;
}

.home__placeholder ul {
  margin: 0;
  padding-left: 20px;
  line-height: 2;
  color: var(--el-text-color-regular);
}

.home__tip {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
