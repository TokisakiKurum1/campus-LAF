<script setup>
import PagePlaceholder from '@/components/PagePlaceholder.vue'
</script>

<template>
  <PagePlaceholder
    title="用户管理"
    description="查看用户列表、启用或禁用账号，处理违规记录。"
    :features="['用户列表与检索', '启用 / 禁用账号', '违规次数与冷却状态']"
  />
</template>
