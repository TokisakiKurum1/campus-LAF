import { defineStore } from 'pinia'
import { listCategories, listLocations } from '@/api/items'

/**
 * 字典缓存：分类与地点在多个页面（列表筛选、发布表单、详情）复用，
 * 一次会话内只请求一次；失效场景很少，需要时调 load(true) 强刷。
 */
export const useDictStore = defineStore('dict', {
  state: () => ({
    categories: [],
    locations: [],
    loaded: false,
    loading: false
  }),

  getters: {
    categoryName: (state) => (id) => state.categories.find((c) => c.id === id)?.name ?? '未分类',
    locationName: (state) => (id) => state.locations.find((l) => l.id === id)?.name ?? '未填写',
    /** 地点按校区/片区聚合，发布表单里可以分组展示 */
    locationGroups: (state) => {
      const groups = new Map()
      for (const location of state.locations) {
        const key = location.group || '其他'
        if (!groups.has(key)) groups.set(key, [])
        groups.get(key).push(location)
      }
      return [...groups.entries()].map(([name, options]) => ({ name, options }))
    }
  },

  actions: {
    async load(force = false) {
      if (this.loading) return
      if (this.loaded && !force) return
      this.loading = true
      try {
        const [categories, locations] = await Promise.all([listCategories(), listLocations()])
        this.categories = categories ?? []
        this.locations = locations ?? []
        this.loaded = true
      } finally {
        this.loading = false
      }
    }
  }
})
