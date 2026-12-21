<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import BackLink from '@/components/shared/BackLink.vue'
import { listReports } from '@/api/admin'
import type { Query } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import CompactReportList from '@/components/admin/CompactReportList.vue'
import { useAdminPage, useCompactReportList } from '@/composables/useAdminPage'
import { reportStatuses, reportTargets } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

type Status = Query<'reports'>['status']
type Target = NonNullable<Query<'reports'>['targetType']>

const route = useRoute()
const compact = useCompactReportList()
const targetType = computed(() => String(route.params.targetType).toUpperCase() as Target)
const targetId = computed(() => Number(route.params.targetId))
const queryStatus = computed<Status>(() => {
  const status = route.query.status
  return typeof status === 'string' && Object.hasOwn(reportStatuses, status) ? status as Status : undefined
})
const status = ref<Status>(queryStatus.value)
const { data, loading, error, page, reload, reset } = useAdminPage(page =>
  listReports({ targetType: targetType.value, targetId: targetId.value, status: status.value, page })
)

watch([targetType, targetId, queryStatus], () => {
  status.value = queryStatus.value
  reset()
})
</script>

<template>
  <section class="stack">
    <nav class="detail-crumb" aria-label="举报导航">
      <BackLink :fallback="{ name: 'admin-reports' }" label="返回举报列表" />
    </nav>

    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">{{ reportTargets[targetType] }} #{{ targetId }} 的举报记录</h1>
      </div>
      <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 条</span>
    </div>

    <div class="surface-bar">
      <div class="tab-strip" role="tablist" aria-label="举报状态">
        <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': !status }" @click="status = undefined; reset()">全部状态</button>
        <button
          v-for="(label, value) in reportStatuses"
          :key="value"
          type="button"
          role="tab"
          class="tab-strip__btn"
          :class="{ 'is-active': status === value }"
          @click="status = value as Status; reset()"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <section class="paper-surface" :class="{ 'task-subsection': !compact }">
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无匹配的举报" @retry="reload">
        <CompactReportList v-if="compact" :tickets="data?.items" :status="status" show-reporter />
        <el-table v-else :data="data?.items ?? []" row-key="id">
          <el-table-column label="举报编号" width="100">
            <template #default="{ row }"><span class="mono">#{{ row.id }}</span></template>
          </el-table-column>
          <el-table-column label="举报人" width="110">
            <template #default="{ row }">
              <router-link v-if="row.reporterId" class="action-link mono" :to="{ name: 'admin-user', params: { userId: row.reporterId } }">
                #{{ row.reporterId }}
              </router-link>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="举报原因" min-width="180" show-overflow-tooltip />
          <el-table-column label="状态" width="110">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="reportStatuses" /></template>
          </el-table-column>
          <el-table-column label="举报时间" min-width="156">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <router-link class="action-link" :to="{ name: 'admin-report-evidence', params: { id: row.id }, query: { status } }">
                查看证据
              </router-link>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </section>
  </section>
</template>
