<script setup>
import { RouterLink, RouterView } from 'vue-router'
</script>

<template>
  <el-container class="layout">
    <el-header class="layout__header">
      <div class="layout__brand">
        <RouterLink to="/">校园失物招领</RouterLink>
      </div>
      <nav class="layout__nav">
        <RouterLink to="/">首页</RouterLink>
        <span class="layout__badge">骨架版</span>
      </nav>
    </el-header>

    <el-main class="layout__main">
      <RouterView />
    </el-main>

    <el-footer class="layout__footer">
      校园失物招领 · 前端骨架（Vue 3 + Vite + Element Plus）
    </el-footer>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100vh;
}

.layout__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--el-border-color-light);
  background: #fff;
}

.layout__brand a {
  font-size: 18px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-decoration: none;
}

.layout__nav {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 14px;
}

.layout__nav a {
  color: var(--el-text-color-regular);
  text-decoration: none;
}

.layout__nav a.router-link-active {
  color: var(--el-color-primary);
}

.layout__badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-size: 12px;
}

.layout__main {
  max-width: 960px;
  width: 100%;
  margin: 0 auto;
  padding: 24px 20px;
}

.layout__footer {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  border-top: 1px solid var(--el-border-color-light);
}
</style>
