<script setup>
import PagePlaceholder from '@/components/PagePlaceholder.vue'
</script>

<template>
  <PagePlaceholder
    title="我的认领"
    description="查看我发起的认领申请与别人对我发布信息的申请。"
    :features="[
      '我发起的认领：待处理 / 已接受 / 已完成 / 已拒绝',
      '我收到的认领：接受或拒绝，同一信息只能接受一条',
      '交接表单与历史记录'
    ]"
  />
</template>
