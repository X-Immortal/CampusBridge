<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { listReports } from '@/api/admin'
import type { Query } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { reportStatuses, reportTargets } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

type Status = Query<'reports'>['status']
type Target = NonNullable<Query<'reports'>['targetType']>

const route = useRoute()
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
      <router-link class="crumb-back" :to="{ name: 'admin-reports' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回举报列表
      </router-link>
    </nav>

    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">{{ reportTargets[targetType] }} #{{ targetId }} 的举报记录</h1>
        <p class="page-subtitle">点开任意举报的证据快照即可对该目标执行合并处分或驳回</p>
      </div>
    </header>

    <div class="surface-bar">
      <div class="actions" role="group" aria-label="举报状态">
        <button type="button" class="filter-chip" :class="{ 'is-active': !status }" @click="status = undefined; reset()">全部状态</button>
        <button
          v-for="(label, value) in reportStatuses"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': status === value }"
          @click="status = value as Status; reset()"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <el-card>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无匹配的举报">
          <el-table-column label="举报编号" width="100">
            <template #default="{ row }"><span class="mono">#{{ row.id }}</span></template>
          </el-table-column>
          <el-table-column label="举报人" width="95">
            <template #default="{ row }"><span class="mono">#{{ row.reporterId }}</span></template>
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
    </el-card>
  </section>
</template>
