<script setup>
import PagePlaceholder from '@/components/PagePlaceholder.vue'
</script>

<template>
  <PagePlaceholder
    title="权限配置"
    description="查看角色与权限点映射；当前版本权限以代码常量为准，此页仅作清单展示与核对。"
    :features="['四类角色：游客 / 学生 / 管理员 / 超级管理员', '36 个 P0 权限点矩阵', '与 docs/04-权限.md 逐行核对']"
  />
</template>
