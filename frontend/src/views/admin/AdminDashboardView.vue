<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { fetchStats } from '@/api/admin'
import { fetchInsight } from '@/api/ai'

/**
 * 统计看板：数据全部来自后端 /api/admin/stats 的实时聚合，
 * 前端不做二次统计，避免"页面数字与数据库对不上"。
 */
const loading = ref(false)
const stats = ref(null)

/** AI 简报：模型不可用时后端会退回规则摘要，这里只负责展示 */
const insight = ref(null)
const insightLoading = ref(false)

const statusEl = ref(null)
const categoryEl = ref(null)
const trendEl = ref(null)
const roleEl = ref(null)
const charts = []

const cards = computed(() => {
  const s = stats.value
  if (!s) return []
  return [
    { label: '信息总数', value: s.totalItems, icon: '📦', color: '#409eff' },
    { label: '当前公开', value: s.publicItems, icon: '✅', color: '#67c23a' },
    { label: '认领单总数', value: s.totalClaims, icon: '🤝', color: '#e6a23c' },
    { label: '注册用户', value: s.totalUsers, icon: '👤', color: '#909399' }
  ]
})

function mount(el, option) {
  if (!el) return null
  const chart = echarts.init(el)
  chart.setOption(option)
  charts.push(chart)
  return chart
}

function baseGrid() {
  return { left: 12, right: 16, top: 40, bottom: 12, containLabel: true }
}

function renderCharts() {
  if (!stats.value) return
  const s = stats.value

  mount(statusEl.value, {
    title: { text: '信息状态分布', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, type: 'scroll' },
    series: [
      {
        type: 'pie',
        radius: ['38%', '62%'],
        center: ['50%', '48%'],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: (s.itemStatus ?? []).map((b) => ({ name: b.label, value: b.value }))
      }
    ]
  })

  mount(categoryEl.value, {
    title: { text: '分类发布量', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: { trigger: 'axis' },
    grid: baseGrid(),
    xAxis: { type: 'category', data: (s.byCategory ?? []).map((b) => b.label), axisLabel: { rotate: 30 } },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        type: 'bar',
        barMaxWidth: 28,
        itemStyle: { borderRadius: [4, 4, 0, 0], color: '#409eff' },
        data: (s.byCategory ?? []).map((b) => b.value)
      }
    ]
  })

  mount(trendEl.value, {
    title: { text: '近 7 天新增信息', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: { trigger: 'axis' },
    grid: baseGrid(),
    xAxis: { type: 'category', boundaryGap: false, data: (s.last7Days ?? []).map((p) => p.date) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        type: 'line',
        smooth: true,
        symbolSize: 6,
        areaStyle: { opacity: 0.15 },
        itemStyle: { color: '#67c23a' },
        data: (s.last7Days ?? []).map((p) => p.value)
      }
    ]
  })

  mount(roleEl.value, {
    title: { text: '用户角色构成', left: 'center', textStyle: { fontSize: 14 } },
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [
      {
        type: 'pie',
        radius: ['45%', '68%'],
        center: ['50%', '48%'],
        label: { formatter: '{b}\n{c}' },
        itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
        data: (s.usersByRole ?? []).map((b) => ({ name: b.label, value: b.value }))
      }
    ]
  })
}

async function load() {
  loading.value = true
  try {
    stats.value = await fetchStats()
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

function resize() {
  charts.forEach((chart) => chart.resize())
}

async function loadInsight() {
  insightLoading.value = true
  try {
    insight.value = await fetchInsight()
  } finally {
    insightLoading.value = false
  }
}

onMounted(() => {
  load()
  loadInsight()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.forEach((chart) => chart.dispose())
  charts.length = 0
})
</script>

<template>
  <div v-loading="loading" class="dashboard">
    <div class="head">
      <div>
        <h2>统计看板</h2>
        <p class="head__tip">数据来自后端实时聚合，页面每刷新一次取一次；只有审核与后台角色可见。</p>
      </div>
      <el-button @click="load">刷新数据</el-button>
    </div>

    <div class="cards">
      <el-card v-for="card in cards" :key="card.label" shadow="never" class="card">
        <div class="card__icon" :style="{ background: card.color + '18', color: card.color }">
          {{ card.icon }}
        </div>
        <div>
          <div class="card__value">{{ card.value }}</div>
          <div class="card__label">{{ card.label }}</div>
        </div>
      </el-card>
    </div>

    <div class="charts">
      <el-card shadow="never" class="chart">
        <div ref="statusEl" class="chart__body"></div>
      </el-card>
      <el-card shadow="never" class="chart">
        <div ref="categoryEl" class="chart__body"></div>
      </el-card>
      <el-card shadow="never" class="chart">
        <div ref="trendEl" class="chart__body"></div>
      </el-card>
      <el-card shadow="never" class="chart">
        <div ref="roleEl" class="chart__body"></div>
      </el-card>
    </div>

    <el-card v-loading="insightLoading" shadow="never" class="insight">
      <template #header>
        <div class="insight__head">
          <span>AI 运营简报</span>
          <el-tag v-if="insight && !insight.available" type="info" effect="plain" size="small">
            规则摘要
          </el-tag>
          <el-tag v-else-if="insight" type="success" effect="plain" size="small">
            {{ insight.model || '模型生成' }}
          </el-tag>
        </div>
      </template>
      <p v-if="insight?.summary" class="insight__text">{{ insight.summary }}</p>
      <el-empty v-else description="暂无简报" :image-size="60" />
      <div v-if="insight?.generatedAt" class="insight__meta">生成时间：{{ insight.generatedAt }}</div>
    </el-card>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="口径说明：公开数只统计「已公开 + 认领中」；分类发布量排除已关闭与已过期之外的状态，与列表页一致。"
    />
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.insight__head {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: 600;
}

.insight__text {
  margin: 0;
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-line;
}

.insight__meta {
  margin-top: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.head h2 {
  margin: 0 0 6px;
  font-size: 20px;
}

.head__tip {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 14px;
}

.card {
  display: flex;
}

.card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
}

.card__icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  font-size: 20px;
}

.card__value {
  font-size: 24px;
  font-weight: 600;
  line-height: 1.2;
}

.card__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.charts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(360px, 1fr));
  gap: 14px;
}

.chart__body {
  width: 100%;
  height: 300px;
}
</style>
