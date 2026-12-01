import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchHealth } from '@/api/health'

/**
 * 后端连通状态：unknown / up / down
 * 首页进入时调用一次，也允许手动重试
 */
export const useBackendStore = defineStore('backend', () => {
  const status = ref('unknown')
  const info = ref(null)
  const loading = ref(false)

  const connected = computed(() => status.value === 'up')

  async function check() {
    loading.value = true
    try {
      info.value = await fetchHealth()
      status.value = info.value?.status === 'up' ? 'up' : 'down'
    } catch {
      info.value = null
      status.value = 'down'
    } finally {
      loading.value = false
    }
  }

  return { status, info, loading, connected, check }
})
