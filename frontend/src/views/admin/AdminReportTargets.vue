<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { reactive } from 'vue'
import { listReportTargets } from '@/api/admin'
import type { Query } from '@/api/types'
import { useAdminPage } from '@/composables/useAdminPage'
import { reportStatuses, reportTargets } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const filters = reactive<Query<'groups'>>({ status: 'PENDING' })
const { data, loading, error, page, reload, reset } = useAdminPage(page => listReportTargets({ ...filters, page }))
</script>

<template>
  <el-card>
    <div class="stack">
      <h1 class="section-title">举报目标</h1>
      <el-form inline>
        <el-form-item label="举报状态">
          <el-select v-model="filters.status" class="admin-filter" @change="reset">
            <el-option v-for="(label, value) in reportStatuses" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标类型">
          <el-select v-model="filters.targetType" clearable placeholder="全部类型" class="admin-filter" @change="reset">
            <el-option v-for="(label, value) in reportTargets" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
      </el-form>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" empty-text="暂无匹配的举报目标">
          <el-table-column label="举报目标" min-width="120">
            <template #default="{ row }"><DisplayLabel :value="row.targetType" :labels="reportTargets" /> #{{ row.targetId }}</template>
          </el-table-column>
          <el-table-column prop="reportCount" label="举报数" min-width="100" />
          <el-table-column label="最近举报时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.lastReportedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <router-link
                :to="{ name: 'admin-report-target', params: { targetType: row.targetType, targetId: row.targetId }, query: { status: filters.status } }"
              >
                查看举报
              </router-link>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </div>
  </el-card>
</template>
