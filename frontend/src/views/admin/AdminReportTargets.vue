<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { listReports, listReportTargets } from '@/api/admin'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import CompactReportList from '@/components/admin/CompactReportList.vue'
import { useAdminPage, useCompactReportList } from '@/composables/useAdminPage'
import { reportStatuses, reportTargets } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

type ViewMode = 'tickets' | 'targets'

const router = useRouter()
const compact = useCompactReportList()
const viewMode = ref<ViewMode>('targets')
const filters = reactive<Query<'reports'>>({ status: 'PENDING' })

const ticketPage = useAdminPage(page => listReports({
  status: filters.status,
  targetType: filters.targetType,
  page
}))

const targetPage = useAdminPage(page => listReportTargets({
  status: filters.status,
  targetType: filters.targetType,
  page
}))

function resetActive() {
  if (viewMode.value === 'tickets') ticketPage.reset()
  else targetPage.reset()
}

watch(viewMode, resetActive)

async function openTarget(row: Schema<'ReportGroup'>) {
  if (!row.targetType || !row.targetId) return
  if (row.reportCount === 1 && row.latestReportId) {
    await router.push({ name: 'admin-report-evidence', params: { id: row.latestReportId }, query: { status: filters.status } })
    return
  }
  await router.push({
    name: 'admin-report-target',
    params: { targetType: row.targetType, targetId: row.targetId },
    query: { status: filters.status }
  })
}
</script>

<template>
  <section class="stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">全站举报处理</h1>
      </div>
      <div class="segment-group" role="group" aria-label="视图切换">
        <button type="button" class="segment-btn" :class="{ 'is-active': viewMode === 'tickets' }" @click="viewMode = 'tickets'">
          全部工单
        </button>
        <button type="button" class="segment-btn" :class="{ 'is-active': viewMode === 'targets' }" @click="viewMode = 'targets'">
          按举报对象
        </button>
      </div>
    </div>

    <div class="surface-bar">
      <div class="tab-strip" role="tablist" aria-label="举报状态">
        <button
          v-for="(label, value) in reportStatuses"
          :key="value"
          type="button"
          role="tab"
          class="tab-strip__btn"
          :class="{ 'is-active': filters.status === value }"
          @click="filters.status = value as Query<'reports'>['status']; resetActive()"
        >
          {{ label }}
        </button>
      </div>
      <el-select v-model="filters.targetType" size="small" clearable placeholder="全部对象类型" aria-label="举报对象类型" class="admin-filter" @change="resetActive">
        <el-option v-for="(label, value) in reportTargets" :key="value" :label="label" :value="value" />
      </el-select>
    </div>

    <section v-if="viewMode === 'tickets'" class="paper-surface" :class="{ 'task-subsection': !compact }">
      <LoadState
        skeleton="table" :loading="ticketPage.loading.value" :error="ticketPage.error.value" @retry="ticketPage.reload"
        :empty="!ticketPage.data.value?.items?.length" empty-text="暂无匹配的举报工单"
      >
        <CompactReportList v-if="compact" :tickets="ticketPage.data.value?.items" :status="filters.status" />
        <el-table v-else :data="ticketPage.data.value?.items ?? []" row-key="id">
          <el-table-column label="工单" width="90">
            <template #default="{ row }"><span class="mono">#{{ row.id }}</span></template>
          </el-table-column>
          <el-table-column label="举报对象" min-width="140">
            <template #default="{ row }">
              <div class="actions">
                <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
                <span class="mono muted">#{{ row.targetId }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="举报原因" min-width="190" show-overflow-tooltip />
          <el-table-column label="状态" width="105">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="reportStatuses" /></template>
          </el-table-column>
          <el-table-column label="举报时间" min-width="156">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <router-link class="action-link" :to="{ name: 'admin-report-evidence', params: { id: row.id }, query: { status: filters.status } }">
                {{ row.status === 'PENDING' ? '处理工单' : '查看证据' }}
              </router-link>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="ticketPage.page.value" :total="ticketPage.data.value?.total" :size="ticketPage.data.value?.size" />
    </section>

    <section v-else class="paper-surface" :class="{ 'task-subsection': !compact }">
      <LoadState
        skeleton="table" :loading="targetPage.loading.value" :error="targetPage.error.value" @retry="targetPage.reload"
        :empty="!targetPage.data.value?.items?.length" empty-text="没有符合条件的举报对象"
      >
        <CompactReportList v-if="compact" :groups="targetPage.data.value?.items" :status="filters.status" @open-target="openTarget" />
        <el-table v-else :data="targetPage.data.value?.items ?? []">
          <el-table-column label="举报对象" min-width="220">
            <template #default="{ row }">
              <div class="target-cell">
                <div class="actions">
                  <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
                  <span class="mono muted">#{{ row.targetId }}</span>
                </div>
                <p v-if="row.targetSummary" class="target-cell__summary">{{ row.targetSummary }}</p>
              </div>
            </template>
          </el-table-column>
          <el-table-column :label="filters.status === 'PENDING' ? '待处理举报' : '举报数'" width="120" align="right">
            <template #default="{ row }">
              <span class="cb-badge cb-badge--warning tabular">{{ row.reportCount ?? 0 }} 条</span>
            </template>
          </el-table-column>
          <el-table-column label="最近举报时间" min-width="170">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.lastReportedAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" link @click="openTarget(row)">
                {{ (row.reportCount ?? 0) === 1 ? '查看证据' : '查看全部' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="targetPage.page.value" :total="targetPage.data.value?.total" :size="targetPage.data.value?.size" />
    </section>
  </section>
</template>

<style scoped>
.target-cell {
  display: grid;
  gap: 2px;
}

.target-cell__summary {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
