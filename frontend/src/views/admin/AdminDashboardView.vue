<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref, watch } from 'vue'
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

const metrics = {
  userTotal: '用户总数', verifiedUserTotal: '已认证用户', postTotal: '帖子总数',
  taskTotal: '任务总数', activeTaskTotal: '活跃任务', completedTaskTotal: '已完成任务',
  pendingVerificationTotal: '待审核实名', pendingReportTotal: '待处理举报',
  pendingContentReviewTotal: '待审核内容', disputedTaskTotal: '争议任务'
} satisfies Record<Exclude<keyof Schema<'DashboardSummary'>, 'updatedAt'>, string>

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
  <div class="stack">
    <h1 class="section-title">运营看板</h1>
    <el-card header="数据汇总">
      <LoadState :loading="overview.loading.value" :error="overview.error.value" @retry="overview.load(dashboardSummary)">
        <el-descriptions v-if="overview.data.value" :column="2" border>
          <el-descriptions-item v-for="(label, field) in metrics" :key="field" :label="label">
            {{ overview.data.value[field] ?? '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ formatDateTime(overview.data.value.updatedAt) }}</el-descriptions-item>
        </el-descriptions>
      </LoadState>
    </el-card>

    <el-card header="待办">
      <LoadState :loading="todos.loading.value" :error="todos.error.value" @retry="todos.load(dashboardTodos)">
        <div class="actions">
          <template v-for="todo in todos.data.value" :key="todo.type">
            <router-link v-if="todo.type" :to="{ name: todoRoutes[todo.type] }">
              {{ todoLabels[todo.type] }} <el-tag effect="plain">{{ todo.count ?? 0 }}</el-tag>
            </router-link>
          </template>
        </div>
      </LoadState>
    </el-card>

    <el-card>
      <template #header>
        <div class="actions">
          <span>新增趋势</span>
          <el-input-number v-model="days" :min="1" :max="30" :step-strictly="true" aria-label="统计天数" />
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
