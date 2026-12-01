<script setup>
import PagePlaceholder from '@/components/PagePlaceholder.vue'
</script>

<template>
  <PagePlaceholder
    title="信息审核"
    description="所有发布先审后发，这里处理待审核的寻物启事与失物招领。"
    :features="['待审核列表与详情', '通过 / 驳回（必填理由）', '批量审核（单次最多 50 条）']"
  />
</template>
