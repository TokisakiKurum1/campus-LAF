<script setup>
import PagePlaceholder from '@/components/PagePlaceholder.vue'
</script>

<template>
  <PagePlaceholder
    title="我的失物信息"
    description="这里汇总当前账号发布的寻物启事与失物招领，可编辑、关闭、重新发布。"
    :features="[
      '按状态筛选：待审核 / 已公开 / 认领中 / 已归还 / 已过期',
      '编辑未进入认领流程的信息',
      '关闭、重新发布与一键复制'
    ]"
  />
</template>
