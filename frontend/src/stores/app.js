import { defineStore } from 'pinia'

/**
 * 全局应用状态（骨架版）
 * 后续放登录用户信息、字典缓存等跨页面数据
 */
export const useAppStore = defineStore('app', {
  state: () => ({
    appName: '校园失物招领',
    // 文案按本轮需求固定为 4.1.11；后端实际落地版本见 docs/02-架构.md（4.1.3）
    backendLabel: 'Spring Boot 4.1.11'
  })
})
