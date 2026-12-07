<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref, watch } from 'vue'
import { ArrowRight } from '@lucide/vue'
import {
  dashboardReportStatus, dashboardReportTargetType, dashboardSummary,
  dashboardTaskStatus, dashboardTodos, dashboardTrends
} from '@/api/admin'
import type { Schema } from '@/api/types'
import { dashboardTodos as todoLabels, reportStatuses, reportTargets } from '@/constants/governance'
import { taskStatuses } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import AdminDistributionPanel from '@/components/admin/AdminDistributionPanel.vue'
import AdminTrendPanel from '@/components/admin/AdminTrendPanel.vue'
import LoadState from '@/components/shared/LoadState.vue'

type MetricKey = Exclude<keyof Schema<'DashboardSummary'>, 'updatedAt'>

const primaryMetrics: { field: MetricKey; label: string; tone?: 'brand' | 'success' | 'warning' }[] = [
  { field: 'pendingVerificationTotal', label: '待审核实名', tone: 'brand' },
  { field: 'pendingContentReviewTotal', label: '待审核内容', tone: 'brand' },
  { field: 'pendingReportTotal', label: '待处理举报', tone: 'warning' },
  { field: 'disputedTaskTotal', label: '争议任务', tone: 'warning' },
  { field: 'activeTaskTotal', label: '活跃任务', tone: 'success' },
  { field: 'completedTaskTotal', label: '已完成任务', tone: 'success' },
  { field: 'userTotal', label: '用户总数' },
  { field: 'verifiedUserTotal', label: '已认证用户' },
  { field: 'taskTotal', label: '任务总数' },
  { field: 'postTotal', label: '帖子总数' }
]

const todoRoutes = {
  VERIFICATION: 'admin-verifications', REPORT: 'admin-reports',
  DISPUTED_TASK: 'admin-disputes', CONTENT_REVIEW: 'admin-content-reviews'
} satisfies Record<NonNullable<Schema<'DashboardTodo'>['type']>, string>

const overview = useRequest<Awaited<ReturnType<typeof dashboardSummary>>>()
const todos = useRequest<Awaited<ReturnType<typeof dashboardTodos>>>()
const trend = useRequest<Awaited<ReturnType<typeof dashboardTrends>>>()
const days = ref<number | undefined>(7)

function refreshTrend() {
  if (days.value !== undefined && Number.isInteger(days.value) && days.value >= 1 && days.value <= 30) {
    void trend.load(() => dashboardTrends({ days: days.value }))
  }
}

void overview.load(dashboardSummary)
void todos.load(dashboardTodos)
watch(days, refreshTrend, { immediate: true })
</script>

<template>
  <div class="stack admin-dashboard">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">运营看板</h1>
        <p class="page-subtitle">待审队列、平台规模与近期新增趋势总览</p>
      </div>
      <span v-if="overview.data.value?.updatedAt" class="mono muted">
        更新于 {{ formatDateTime(overview.data.value.updatedAt) }}
      </span>
    </header>

    <LoadState :loading="overview.loading.value" :error="overview.error.value" @retry="overview.load(dashboardSummary)">
      <div v-if="overview.data.value" class="kpi-grid">
        <div v-for="item in primaryMetrics" :key="item.field" class="kpi-tile">
          <span class="kpi-tile__label">{{ item.label }}</span>
          <strong class="kpi-tile__value mono" :class="item.tone && `kpi-tile__value--${item.tone}`">
            {{ overview.data.value[item.field] ?? '—' }}
          </strong>
        </div>
      </div>
    </LoadState>

    <el-card header="快捷待办队列">
      <LoadState :loading="todos.loading.value" :error="todos.error.value" @retry="todos.load(dashboardTodos)">
        <div class="todo-grid">
          <template v-for="todo in todos.data.value" :key="todo.type">
            <router-link v-if="todo.type" class="todo-tile" :to="{ name: todoRoutes[todo.type] }">
              <span class="todo-tile__label">{{ todoLabels[todo.type] }}</span>
              <span class="todo-tile__right">
                <span class="reward-badge">{{ todo.count ?? 0 }}</span>
                <ArrowRight :size="14" aria-hidden="true" />
              </span>
            </router-link>
          </template>
        </div>
      </LoadState>
    </el-card>

    <el-card>
      <template #header>
        <div class="actions">
          <span>新增趋势</span>
          <el-input-number v-model="days" size="small" :min="1" :max="30" :step-strictly="true" aria-label="统计天数" />
          <span class="muted">天</span>
        </div>
      </template>
      <LoadState :loading="trend.loading.value" :error="trend.error.value" @retry="refreshTrend">
        <AdminTrendPanel v-if="trend.data.value" :trend="trend.data.value" />
      </LoadState>
    </el-card>

    <div class="card-grid">
      <AdminDistributionPanel header="任务状态分布" :labels="taskStatuses" :fetch-data="dashboardTaskStatus" />
      <AdminDistributionPanel header="举报状态分布" :labels="reportStatuses" :fetch-data="dashboardReportStatus" />
      <AdminDistributionPanel header="举报对象分布" :labels="reportTargets" :fetch-data="dashboardReportTargetType" />
    </div>
  </div>
</template>

<style scoped>
.admin-dashboard {
  gap: 20px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(175px, 1fr));
  gap: 12px;
}

.kpi-tile {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
}

.kpi-tile__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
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

.kpi-tile__value--warning {
  color: var(--color-warning);
}

.todo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 10px;
}

.todo-tile {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 11px 14px;
  background: var(--color-surface-elevated);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  transition: border-color var(--transition-fast), background-color var(--transition-fast);
}

.todo-tile:hover {
  border-color: var(--color-border-ink);
  background: var(--color-surface-hover);
}

.todo-tile__label {
  font-size: var(--font-size-sm);
  font-weight: 600;
}

.todo-tile__right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--color-text-muted);
}
</style>
