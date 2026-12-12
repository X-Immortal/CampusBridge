<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  dashboardReportStatus, dashboardReportTargetType, dashboardSummary,
  dashboardTaskStatus, dashboardTrends
} from '@/api/admin'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { reportStatuses, reportTargets } from '@/constants/governance'
import { taskStatuses } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import AdminDistributionPanel from '@/components/admin/AdminDistributionPanel.vue'
import AdminTrendPanel from '@/components/admin/AdminTrendPanel.vue'
import LoadState from '@/components/shared/LoadState.vue'

defineProps<{ todos: { name: string; label: string; count?: number }[] }>()

type MetricKey = Exclude<keyof Schema<'DashboardSummary'>, 'updatedAt'>

const scaleMetrics: { field: MetricKey; label: string; tone?: 'brand' | 'success' }[] = [
  { field: 'userTotal', label: '注册用户' },
  { field: 'verifiedUserTotal', label: '已实名用户', tone: 'brand' },
  { field: 'taskTotal', label: '累计任务' },
  { field: 'activeTaskTotal', label: '招募及进行中任务', tone: 'success' },
  { field: 'completedTaskTotal', label: '已完成任务', tone: 'success' },
  { field: 'postTotal', label: '社区帖子' }
]

const overview = useRequest<Awaited<ReturnType<typeof dashboardSummary>>>()
const trend = useRequest<Awaited<ReturnType<typeof dashboardTrends>>>()
const days = ref<number>(7)
const dayPresets = [7, 14, 30]

const verifiedRatio = computed(() => {
  const total = overview.data.value?.userTotal ?? 0
  const verified = overview.data.value?.verifiedUserTotal ?? 0
  return total > 0 ? `${Math.round((verified / total) * 100)}%` : '0%'
})

function refreshTrend() {
  if (Number.isInteger(days.value) && days.value >= 1 && days.value <= 30) {
    void trend.load(() => dashboardTrends({ days: days.value }))
  }
}

void overview.load(dashboardSummary)
watch(days, refreshTrend, { immediate: true })
</script>

<template>
  <div class="stack stack--lg">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">运营看板</h1>
      </div>
      <span v-if="overview.data.value?.updatedAt" class="muted tabular">
        数据更新于 {{ formatDateTime(overview.data.value.updatedAt) }}
      </span>
    </div>

    <section class="stack stack--sm">
      <h2 class="group-heading">待处理</h2>
      <nav class="dashboard-queues" aria-label="待处理队列">
        <router-link v-for="item in todos" :key="item.name" :to="{ name: item.name }">
          {{ item.label }}<strong class="tabular">{{ item.count ?? '—' }}</strong>
        </router-link>
      </nav>
    </section>
    <section class="stack stack--sm">
      <h2 class="group-heading">平台运行规模</h2>
      <LoadState :loading="overview.loading.value" :error="overview.error.value" @retry="overview.load(dashboardSummary)">
        <div v-if="overview.data.value" class="kpi-grid">
          <div v-for="item in scaleMetrics" :key="item.field" class="paper-surface kpi-tile">
            <span class="kpi-tile__label">{{ item.label }}</span>
            <div class="kpi-tile__row">
              <strong class="kpi-tile__value tabular" :class="item.tone && `kpi-tile__value--${item.tone}`">
                {{ overview.data.value[item.field] ?? '—' }}
              </strong>
              <span v-if="item.field === 'verifiedUserTotal'" class="kpi-tile__ratio tabular">
                实名率 {{ verifiedRatio }}
              </span>
            </div>
          </div>
        </div>
      </LoadState>
    </section>

    <section class="paper-surface task-subsection">
      <header class="task-subsection__heading">
        <h2>近期新增走势</h2>
        <div class="trend-controls">
          <div class="segment-group" role="group" aria-label="趋势时间范围">
            <button
              v-for="preset in dayPresets"
              :key="preset"
              type="button"
              class="segment-btn"
              :class="{ 'is-active': days === preset }"
              @click="days = preset"
            >
              近 {{ preset }} 天
            </button>
          </div>
          <el-input-number v-model="days" size="small" :min="1" :max="30" :step-strictly="true" aria-label="自定义天数" style="width: 96px" />
        </div>
      </header>
      <LoadState :loading="trend.loading.value" :error="trend.error.value" @retry="refreshTrend">
        <AdminTrendPanel v-if="trend.data.value" :trend="trend.data.value" />
      </LoadState>
    </section>

    <div class="card-grid">
      <AdminDistributionPanel header="任务状态分布" :labels="taskStatuses" :fetch-data="dashboardTaskStatus" />
      <AdminDistributionPanel header="举报状态分布" :labels="reportStatuses" :fetch-data="dashboardReportStatus" />
      <AdminDistributionPanel header="举报对象分布" :labels="reportTargets" :fetch-data="dashboardReportTargetType" />
    </div>
  </div>
</template>

<style scoped>
.dashboard-queues { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 8px; }
.dashboard-queues a {
  display: flex; justify-content: space-between; align-items: center;
  padding: 12px 16px; color: var(--color-brand); border-radius: var(--radius-control);
  background: var(--color-surface-hover);
}
.dashboard-queues a:hover { text-decoration: underline; }
.dashboard-queues strong { font-size: 1.2rem; }

.group-heading {
  margin: 0;
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.kpi-tile {
  display: grid;
  gap: 6px;
  padding: 16px 18px;
  border: 0;
  background: var(--color-surface-subtle);
}

.kpi-tile__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.kpi-tile__row {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 6px;
}

.kpi-tile__value {
  font-size: 1.55rem;
  line-height: 1.1;
  color: var(--color-text);
}

.kpi-tile__value--brand {
  color: var(--color-brand);
}

.kpi-tile__value--success {
  color: var(--color-success);
}

.kpi-tile__ratio {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.trend-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
@media (min-width: 1500px) { .kpi-grid { grid-template-columns: repeat(6, minmax(0, 1fr)); } }
@media (max-width: 600px) { .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
