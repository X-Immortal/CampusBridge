<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getReportDecision, listMyReports } from '@/api/report'
import type { Query } from '@/api/types'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useRequest } from '@/composables/useRequest'
import { moderationActions, reportSeverities, reportStatuses, reportTargets } from '@/constants/governance'
import { useRoute, useRouter } from 'vue-router'

const page = ref(1)
const status = ref<Query<'mine'>['status']>()
const route = useRoute()
const router = useRouter()
const selected = computed(() => Number(route.params.reportId))
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listMyReports>>>()
const decision = useRequest<Awaited<ReturnType<typeof getReportDecision>>>()
const reload = () => load(() => listMyReports({ status: status.value, page: page.value }))
const loadDecision = () => decision.load(() => getReportDecision(selected.value))
watch(page, reload, { immediate: true })
watch(selected, (id) => { if (id > 0) void loadDecision() }, { immediate: true })

function selectStatus(next?: Query<'mine'>['status']) {
  if (status.value === next) return
  status.value = next
  if (page.value === 1) void reload()
  else page.value = 1
}
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">我的举报</h1>
        <p class="page-subtitle">追踪你提交的违规举报处理进度与管理员结案决定</p>
      </div>
    </header>

    <div class="surface-bar">
      <div class="actions" role="group" aria-label="按举报状态筛选">
        <button type="button" class="filter-chip" :class="{ 'is-active': !status }" @click="selectStatus(undefined)">全部状态</button>
        <button
          v-for="(label, value) in reportStatuses"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': status === value }"
          @click="selectStatus(value as Query<'mine'>['status'])"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <el-card>
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无举报记录" @retry="reload">
        <el-table :data="data?.items ?? []">
          <el-table-column label="举报对象" min-width="135">
            <template #default="{ row }">
              <div class="actions">
                <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
                <span class="mono muted">#{{ row.targetId }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="举报原因" min-width="150" />
          <el-table-column prop="description" label="情况说明" min-width="200" show-overflow-tooltip />
          <el-table-column label="状态" width="115">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="reportStatuses" /></template>
          </el-table-column>
          <el-table-column label="处理结果" width="110">
            <template #default="{ row }">
              <router-link v-if="row.id && row.status !== 'PENDING'" class="action-link" :to="{ name: 'report-decision', params: { reportId: row.id } }">
                查看决定
              </router-link>
              <span v-else class="muted">处理中</span>
            </template>
          </el-table-column>
        </el-table>
        <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
      </LoadState>
    </el-card>

    <el-dialog
      :model-value="selected > 0"
      title="举报处理决定"
      width="min(92vw, 560px)"
      @update:model-value="open => { if (!open) router.replace({ name: 'reports' }) }"
    >
      <LoadState :loading="decision.loading.value" :error="decision.error.value" :empty="!decision.data.value" @retry="loadDecision">
        <el-descriptions v-if="decision.data.value" :column="1" border>
          <el-descriptions-item label="处理结果"><DisplayLabel :value="decision.data.value.action" :labels="moderationActions" /></el-descriptions-item>
          <el-descriptions-item v-if="decision.data.value.severity" label="处分程度"><DisplayLabel :value="decision.data.value.severity" :labels="reportSeverities" /></el-descriptions-item>
          <el-descriptions-item v-if="decision.data.value.creditDeducted" label="扣减信用"><span class="tabular">-{{ decision.data.value.creditDeducted }} 分</span></el-descriptions-item>
          <el-descriptions-item v-if="decision.data.value.accountDisabled" label="账户状态"><span class="cb-badge cb-badge--danger">已禁用</span></el-descriptions-item>
          <el-descriptions-item label="处理说明"><div class="preserve-lines">{{ decision.data.value.decisionNote || '—' }}</div></el-descriptions-item>
        </el-descriptions>
      </LoadState>
    </el-dialog>
  </section>
</template>
