<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { listReports } from '@/api/admin'
import type { Query } from '@/api/types'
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
  <div class="stack">
    <router-link :to="{ name: 'admin-reports' }">返回举报目标</router-link>
    <el-card>
      <div class="stack">
        <h1 class="section-title">{{ reportTargets[targetType] }} #{{ targetId }} 的举报</h1>
        <el-form inline>
          <el-form-item label="举报状态">
            <el-select v-model="status" clearable placeholder="全部状态" class="admin-filter" @change="reset">
              <el-option v-for="(label, value) in reportStatuses" :key="value" :label="label" :value="value" />
            </el-select>
          </el-form-item>
        </el-form>
        <LoadState :loading="loading" :error="error" @retry="reload">
          <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无匹配的举报">
            <el-table-column prop="id" label="举报编号" min-width="100" />
            <el-table-column prop="reporterId" label="举报人" min-width="90" />
            <el-table-column prop="reason" label="举报原因" min-width="150" show-overflow-tooltip />
            <el-table-column label="状态" min-width="105">
              <template #default="{ row }"><DisplayLabel :value="row.status" :labels="reportStatuses" /></template>
            </el-table-column>
            <el-table-column label="举报时间" min-width="170">
              <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <router-link :to="{ name: 'admin-report-evidence', params: { id: row.id }, query: { status } }">
                  查看证据
                </router-link>
              </template>
            </el-table-column>
          </el-table>
        </LoadState>
        <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
      </div>
    </el-card>
  </div>
</template>
