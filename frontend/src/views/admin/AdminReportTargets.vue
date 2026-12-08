<script setup lang="ts">
import { reactive } from 'vue'
import { listReportTargets } from '@/api/admin'
import type { Query } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { reportStatuses, reportTargets } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const filters = reactive<Query<'groups'>>({ status: 'PENDING' })
const { data, loading, error, page, reload, reset } = useAdminPage(page => listReportTargets({ ...filters, page }))
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">全站举报处理</h1>
        <p class="page-subtitle">按被举报对象聚合展示，同一目标的多条待处理举报可合并一次结案与扣分</p>
      </div>
      <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 个目标</span>
    </header>

    <div class="surface-bar">
      <div class="actions" role="group" aria-label="举报状态">
        <button
          v-for="(label, value) in reportStatuses"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': filters.status === value }"
          @click="filters.status = value as Query<'groups'>['status']; reset()"
        >
          {{ label }}
        </button>
      </div>
      <el-select v-model="filters.targetType" size="small" clearable placeholder="全部目标类型" class="admin-filter" @change="reset">
        <el-option v-for="(label, value) in reportTargets" :key="value" :label="label" :value="value" />
      </el-select>
    </div>

    <el-card>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" empty-text="暂无匹配的举报目标">
          <el-table-column label="举报对象" min-width="150">
            <template #default="{ row }">
              <div class="actions">
                <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
                <span class="mono muted">#{{ row.targetId }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="累计举报数" width="120" align="right">
            <template #default="{ row }">
              <span class="cb-badge cb-badge--warning tabular">{{ row.reportCount ?? 0 }} 条</span>
            </template>
          </el-table-column>
          <el-table-column label="最近举报时间" min-width="170">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.lastReportedAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <router-link
                class="action-link"
                :to="{ name: 'admin-report-target', params: { targetType: row.targetType, targetId: row.targetId }, query: { status: filters.status } }"
              >
                查看举报
              </router-link>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </el-card>
  </section>
</template>
