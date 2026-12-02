<script setup>
import { computed } from 'vue'

/**
 * 状态标签：把后端的状态码翻译成中文 + 颜色。
 * 状态清单与后端 ItemStatusMachine / OrderStatusMachine 保持一致。
 */
const props = defineProps({
  status: { type: String, required: true },
  kind: { type: String, default: 'item' } // item | claim
})

const ITEM_STATUS = {
  PENDING_REVIEW: { label: '待审核', type: 'warning' },
  PUBLISHED: { label: '已公开', type: 'success' },
  CLAIMING: { label: '认领中', type: 'primary' },
  RETURNED: { label: '已归还', type: 'info' },
  REJECTED: { label: '已驳回', type: 'danger' },
  CLOSED: { label: '已关闭', type: 'info' },
  TAKEN_DOWN: { label: '已下架', type: 'danger' },
  EXPIRED: { label: '已过期', type: 'info' }
}

const CLAIM_STATUS = {
  PENDING: { label: '待处理', type: 'warning' },
  ACCEPTED: { label: '待交接', type: 'primary' },
  COMPLETED: { label: '已完成', type: 'success' },
  REJECTED: { label: '已拒绝', type: 'danger' },
  CANCELLED: { label: '已取消', type: 'info' },
  EXPIRED: { label: '已失效', type: 'info' }
}

const meta = computed(() => {
  const table = props.kind === 'claim' ? CLAIM_STATUS : ITEM_STATUS
  return table[props.status] ?? { label: props.status || '未知', type: 'info' }
})
</script>

<template>
  <el-tag :type="meta.type" effect="light" size="small">{{ meta.label }}</el-tag>
</template>
