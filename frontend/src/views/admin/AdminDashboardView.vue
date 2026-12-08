<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ArrowRight, BadgeCheck, FileCheck2, Flag, Scale } from '@lucide/vue'
import {
  dashboardReportStatus, dashboardReportTargetType, dashboardSummary,
  dashboardTaskStatus, dashboardTodos, dashboardTrends
} from '@/api/admin'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { dashboardTodos as todoLabels, reportStatuses, reportTargets } from '@/constants/governance'
import { taskStatuses } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import AdminDistributionPanel from '@/components/admin/AdminDistributionPanel.vue'
import AdminTrendPanel from '@/components/admin/AdminTrendPanel.vue'
import LoadState from '@/components/shared/LoadState.vue'

type TodoType = NonNullable<Schema<'DashboardTodo'>['type']>
type MetricKey = Exclude<keyof Schema<'DashboardSummary'>, 'updatedAt'>

const scaleMetrics: { field: MetricKey; label: string; tone?: 'brand' | 'success' }[] = [
  { field: 'userTotal', label: '注册用户' },
  { field: 'verifiedUserTotal', label: '已实名用户', tone: 'brand' },
  { field: 'taskTotal', label: '累计任务' },
  { field: 'activeTaskTotal', label: '进行中任务', tone: 'success' },
  { field: 'completedTaskTotal', label: '已完成任务', tone: 'success' },
  { field: 'postTotal', label: '社区帖子' }
]

const todoMeta: Record<TodoType, { route: string; icon: typeof BadgeCheck; tone: 'brand' | 'warning' | 'danger' }> = {
  VERIFICATION: { route: 'admin-verifications', icon: BadgeCheck, tone: 'brand' },
  CONTENT_REVIEW: { route: 'admin-content-reviews', icon: FileCheck2, tone: 'brand' },
  REPORT: { route: 'admin-reports', icon: Flag, tone: 'warning' },
  DISPUTED_TASK: { route: 'admin-disputes', icon: Scale, tone: 'danger' }
}

const overview = useRequest<Awaited<ReturnType<typeof dashboardSummary>>>()
const todos = useRequest<Awaited<ReturnType<typeof dashboardTodos>>>()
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
void todos.load(dashboardTodos)
watch(days, refreshTrend, { immediate: true })
</script>

<template>
  <div class="stack stack--lg">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">运营看板</h1>
        <p class="page-subtitle">集中查看治理待办队列、平台核心规模与近期新增走势</p>
      </div>
      <span v-if="overview.data.value?.updatedAt" class="muted tabular">
        更新于 {{ formatDateTime(overview.data.value.updatedAt) }}
      </span>
    </header>

    <section class="stack stack--sm">
      <h2 class="group-heading">待处理治理队列</h2>
      <LoadState :loading="todos.loading.value" :error="todos.error.value" @retry="todos.load(dashboardTodos)">
        <div class="todo-grid">
          <template v-for="todo in todos.data.value" :key="todo.type">
            <router-link
              v-if="todo.type"
              class="todo-card"
              :class="`todo-card--${todoMeta[todo.type].tone}`"
              :to="{ name: todoMeta[todo.type].route }"
            >
              <div class="todo-card__top">
                <span class="todo-card__icon">
                  <component :is="todoMeta[todo.type].icon" :size="17" aria-hidden="true" />
                </span>
                <span class="todo-card__label">{{ todoLabels[todo.type] }}</span>
                <ArrowRight :size="14" class="todo-card__arrow" aria-hidden="true" />
              </div>
              <div class="todo-card__bottom">
                <strong class="todo-card__count tabular">{{ todo.count ?? 0 }}</strong>
                <span class="todo-card__hint">{{ (todo.count ?? 0) > 0 ? '待处理' : '已清空' }}</span>
              </div>
            </router-link>
          </template>
        </div>
      </LoadState>
    </section>

    <section class="stack stack--sm">
      <h2 class="group-heading">平台运行规模</h2>
      <LoadState :loading="overview.loading.value" :error="overview.error.value" @retry="overview.load(dashboardSummary)">
        <div v-if="overview.data.value" class="kpi-grid">
          <div v-for="item in scaleMetrics" :key="item.field" class="kpi-tile">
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

    <el-card>
      <template #header>
        <div class="trend-header">
          <span>近期新增走势</span>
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
.group-heading {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-muted);
}

.todo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
  gap: 14px;
}

.todo-card {
  display: grid;
  gap: 12px;
  padding: 16px 18px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}

.todo-card:hover {
  border-color: var(--color-brand);
  box-shadow: var(--shadow-card-hover);
}

.todo-card__top {
  display: flex;
  align-items: center;
  gap: 8px;
}

.todo-card__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-control);
  background: var(--color-brand-soft);
  color: var(--color-brand);
}

.todo-card--warning .todo-card__icon {
  background: var(--color-warning-bg);
  color: var(--color-warning);
}

.todo-card--danger .todo-card__icon {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.todo-card__label {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
}

.todo-card__arrow {
  margin-inline-start: auto;
  color: var(--color-text-muted);
}

.todo-card__bottom {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.todo-card__count {
  font-size: 1.75rem;
  line-height: 1;
  color: var(--color-text);
}

.todo-card--brand .todo-card__count {
  color: var(--color-brand);
}

.todo-card--warning .todo-card__count {
  color: var(--color-warning);
}

.todo-card--danger .todo-card__count {
  color: var(--color-danger);
}

.todo-card__hint {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 160px), 1fr));
  gap: 12px;
}

.kpi-tile {
  display: grid;
  gap: 6px;
  padding: 15px 17px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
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
  font-size: 1.5rem;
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

.trend-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.trend-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
</style>
