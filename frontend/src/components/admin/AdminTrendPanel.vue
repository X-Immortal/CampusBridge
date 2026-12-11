<script setup lang="ts">
import { computed, ref } from 'vue'
import type { Schema } from '@/api/types'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{ trend: Schema<'DashboardTrend'> }>()
const showTable = ref(false)

const series = [
  { key: 'newUsers', label: '新增用户', color: 'var(--color-brand)' },
  { key: 'newTasks', label: '新增任务', color: 'var(--color-success)' },
  { key: 'newPosts', label: '新增帖子', color: 'var(--color-info)' }
] as const

const rows = computed(() => props.trend.days?.map((day, index) => ({
  day,
  newUsers: props.trend.newUsers?.[index] ?? 0,
  newTasks: props.trend.newTasks?.[index] ?? 0,
  newPosts: props.trend.newPosts?.[index] ?? 0
})) ?? [])

const totals = computed(() => ({
  newUsers: rows.value.reduce((s, r) => s + r.newUsers, 0),
  newTasks: rows.value.reduce((s, r) => s + r.newTasks, 0),
  newPosts: rows.value.reduce((s, r) => s + r.newPosts, 0)
}))

const chartW = 760
const chartH = 220
const pad = { top: 18, right: 20, bottom: 32, left: 36 }
const plotW = chartW - pad.left - pad.right
const plotH = chartH - pad.top - pad.bottom

const maxValue = computed(() => {
  const peak = Math.max(1, ...rows.value.flatMap(r => [r.newUsers, r.newTasks, r.newPosts]))
  return peak <= 4 ? 4 : Math.ceil(peak / 4) * 4
})

const yTicks = computed(() => [0, 0.25, 0.5, 0.75, 1].map(ratio => ({
  value: Math.round(maxValue.value * ratio),
  y: pad.top + plotH * (1 - ratio)
})))

function xAt(index: number) {
  const n = rows.value.length
  if (n <= 1) return pad.left + plotW / 2
  return pad.left + (index / (n - 1)) * plotW
}

function yAt(value: number) {
  return pad.top + plotH - (value / maxValue.value) * plotH
}

function pointsFor(key: 'newUsers' | 'newTasks' | 'newPosts') {
  return rows.value.map((r, i) => `${xAt(i).toFixed(1)},${yAt(r[key]).toFixed(1)}`).join(' ')
}

const xLabelStep = computed(() => Math.max(1, Math.ceil(rows.value.length / 8)))
</script>

<template>
  <div v-if="!rows.length">
    <EmptyState text="暂无趋势数据" />
  </div>
  <div v-else class="trend-panel">
    <div class="trend-summary">
      <div class="trend-legend">
        <span class="muted">期间合计</span>
        <span v-for="item in series" :key="item.key" class="legend-item tabular">
          <span class="legend-swatch" :style="{ backgroundColor: item.color }" aria-hidden="true" />
          <span>{{ item.label }}</span>
          <strong>{{ totals[item.key] }}</strong>
        </span>
      </div>
      <el-button link size="small" @click="showTable = !showTable">
        {{ showTable ? '隐藏明细表' : '查看每日明细' }}
      </el-button>
    </div>

    <div class="chart-wrap">
      <svg :viewBox="`0 0 ${chartW} ${chartH}`" class="trend-svg" role="img" aria-label="近期新增趋势折线图">
        <g v-for="tick in yTicks" :key="tick.value">
          <line :x1="pad.left" :x2="chartW - pad.right" :y1="tick.y" :y2="tick.y" class="grid-line" stroke-width="1" />
          <text :x="pad.left - 8" :y="tick.y + 4" text-anchor="end" class="axis-label">{{ tick.value }}</text>
        </g>

        <g v-for="(row, idx) in rows" :key="row.day">
          <text
            v-if="idx % xLabelStep === 0 || idx === rows.length - 1"
            :x="xAt(idx)"
            :y="chartH - 8"
            text-anchor="middle"
            class="axis-label"
          >
            {{ row.day }}
          </text>
        </g>

        <g v-for="item in series" :key="item.key">
          <polyline
            fill="none"
            :stroke="item.color"
            stroke-width="2.2"
            stroke-linecap="round"
            stroke-linejoin="round"
            :points="pointsFor(item.key)"
          />
          <circle
            v-for="(row, idx) in rows"
            :key="`${item.key}-${row.day}`"
            :cx="xAt(idx)"
            :cy="yAt(row[item.key])"
            r="3.2"
            fill="var(--color-surface)"
            :stroke="item.color"
            stroke-width="2"
          >
            <title>{{ row.day }} · {{ item.label }}：{{ row[item.key] }}</title>
          </circle>
        </g>
      </svg>
    </div>

    <el-table v-if="showTable" :data="rows" row-key="day" size="small">
      <el-table-column prop="day" label="日期" width="110" />
      <el-table-column prop="newUsers" label="新增用户" align="right" />
      <el-table-column prop="newTasks" label="新增任务" align="right" />
      <el-table-column prop="newPosts" label="新增帖子" align="right" />
    </el-table>
  </div>
</template>

<style scoped>
.trend-panel {
  display: grid;
  gap: 14px;
}

.trend-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.trend-legend {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px 20px;
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.legend-item strong {
  color: var(--color-text);
  font-size: var(--font-size-sm);
}

.legend-swatch {
  width: 10px;
  height: 10px;
  border-radius: var(--radius-xs);
  flex-shrink: 0;
}

.grid-line {
  stroke: var(--color-divider);
}

.chart-wrap {
  width: 100%;
  overflow-x: auto;
}

.trend-svg {
  width: 100%;
  min-width: 480px;
  height: auto;
  display: block;
}

.axis-label {
  font-size: 11px;
  fill: var(--color-text-muted);
  font-variant-numeric: tabular-nums;
}
</style>
