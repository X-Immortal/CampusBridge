<script setup lang="ts">
import { reactive } from 'vue'
import { listContentReviews } from '@/api/admin'
import type { Query } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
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
  <section class="stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">发布前审核</h1>
      </div>
      <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 条</span>
    </div>

    <div class="surface-bar">
      <div class="tab-strip" role="tablist" aria-label="工单状态">
        <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': !filters.status }" @click="filters.status = undefined; reset()">全部状态</button>
        <button
          v-for="(label, value) in contentReviewStatuses"
          :key="value"
          type="button"
          role="tab"
          class="tab-strip__btn"
          :class="{ 'is-active': filters.status === value }"
          @click="filters.status = value as Query<'tickets'>['status']; reset()"
        >
          {{ label }}
        </button>
      </div>
      <el-select v-model="filters.targetType" size="small" clearable placeholder="全部内容类型" class="admin-filter" @change="reset">
        <el-option v-for="(label, value) in targetTypes" :key="value" :label="label" :value="value" />
      </el-select>
    </div>

    <section class="paper-surface task-subsection">
      <LoadState skeleton="table" :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无匹配的审核工单">
          <el-table-column label="工单" width="90">
            <template #default="{ row }"><span class="mono">#{{ row.id }}</span></template>
          </el-table-column>
          <el-table-column label="审核对象" min-width="130">
            <template #default="{ row }">
              <div class="actions">
                <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
                <span class="mono muted">#{{ row.targetId }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="内容标题" min-width="180" show-overflow-tooltip>
            <template #default="{ row }"><strong>{{ row.textSnapshot?.title ?? '—' }}</strong></template>
          </el-table-column>
          <el-table-column prop="hitReason" label="送审原因" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" width="110">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="contentReviewStatuses" /></template>
          </el-table-column>
          <el-table-column label="提交时间" min-width="156">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="105" fixed="right">
            <template #default="{ row }">
              <router-link class="action-link" :to="{ name: 'admin-content-review', params: { id: row.id } }">
                查看工单
              </router-link>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </section>
  </section>
</template>
