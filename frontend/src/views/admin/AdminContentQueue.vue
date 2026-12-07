<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { reactive } from 'vue'
import { listContentReviews } from '@/api/admin'
import type { Query } from '@/api/types'
import { contentReviewStatuses, reportTargets } from '@/constants/governance'
import { useAdminPage } from '@/composables/useAdminPage'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const targetTypes = { POST: '帖子', TASK: '任务' } satisfies Record<NonNullable<Query<'tickets'>['targetType']>, string>
const filters = reactive<Query<'tickets'>>({ status: 'PENDING' })
const { data, loading, error, page, reload, reset } = useAdminPage(page => listContentReviews({ ...filters, page }))
</script>

<template>
  <el-card>
    <div class="stack">
      <h1 class="section-title">内容审核</h1>
      <el-form inline label-position="left">
        <el-form-item label="工单状态">
          <el-select v-model="filters.status" clearable placeholder="全部状态" class="admin-filter" @change="reset">
            <el-option v-for="(label, value) in contentReviewStatuses" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容类型">
          <el-select v-model="filters.targetType" clearable placeholder="全部类型" class="admin-filter" @change="reset">
            <el-option v-for="(label, value) in targetTypes" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
      </el-form>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无匹配的审核工单">
          <el-table-column prop="id" label="工单" min-width="90" />
          <el-table-column label="审核对象" min-width="120">
            <template #default="{ row }"><DisplayLabel :value="row.targetType" :labels="reportTargets" /> #{{ row.targetId }}</template>
          </el-table-column>
          <el-table-column label="标题" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.textSnapshot?.title ?? '—' }}</template>
          </el-table-column>
          <el-table-column prop="hitReason" label="送审原因" min-width="145" show-overflow-tooltip />
          <el-table-column label="状态" min-width="100">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="contentReviewStatuses" /></template>
          </el-table-column>
          <el-table-column label="提交时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="105">
            <template #default="{ row }">
              <router-link :to="{ name: 'admin-content-review', params: { id: row.id } }">查看工单</router-link>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </div>
  </el-card>
</template>
