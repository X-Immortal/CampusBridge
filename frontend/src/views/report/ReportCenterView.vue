<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { ArrowRight, ExternalLink } from '@lucide/vue'
import { getReportDecision, listMyReports } from '@/api/report'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useRequest } from '@/composables/useRequest'
import { moderationActions, reportSeverities, reportStatuses, reportTargets } from '@/constants/governance'

type MyReport = Schema<'MyReport'>

const page = ref(1)
const status = ref<Query<'mine'>['status']>()
const route = useRoute()
const router = useRouter()
const routeReportId = computed(() => Number(route.params.reportId) || 0)
const inspectedReport = ref<MyReport | null>(null)

const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listMyReports>>>()
const decision = useRequest<Awaited<ReturnType<typeof getReportDecision>>>()

const reload = () => load(() => listMyReports({ status: status.value, page: page.value }))
const loadDecision = (id: number) => decision.load(() => getReportDecision(id))

const activeReport = computed<MyReport | undefined>(() => {
  if (inspectedReport.value) return inspectedReport.value
  if (routeReportId.value > 0) {
    return data.value?.items?.find(item => item.id === routeReportId.value)
  }
  return undefined
})

const dialogOpen = computed(() => Boolean(inspectedReport.value) || routeReportId.value > 0)
const shouldShowDecision = computed(() => {
  if (routeReportId.value > 0) return true
  return Boolean(activeReport.value && activeReport.value.status !== 'PENDING')
})

watch(page, reload, { immediate: true })
watch(routeReportId, (id) => {
  if (id > 0) {
    decision.data.value = undefined
    void loadDecision(id)
  }
}, { immediate: true })

function selectStatus(next?: Query<'mine'>['status']) {
  if (status.value === next) return
  status.value = next
  if (page.value === 1) void reload()
  else page.value = 1
}

function targetLink(targetType?: string, targetId?: number): RouteLocationRaw | undefined {
  if (!targetType || !targetId) return undefined
  if (targetType === 'POST' && router.hasRoute('post-detail')) return { name: 'post-detail', params: { postId: targetId } }
  if (targetType === 'TASK' && router.hasRoute('task-detail')) return { name: 'task-detail', params: { taskId: targetId } }
  if (targetType === 'USER' && router.hasRoute('user-profile')) return { name: 'user-profile', params: { userId: targetId } }
  return undefined
}

function openDetail(row: MyReport) {
  inspectedReport.value = row
  decision.data.value = undefined
  decision.error.value = ''
  if (row.id && row.status !== 'PENDING') {
    void loadDecision(row.id)
  }
}

function closeDetail() {
  inspectedReport.value = null
  if (routeReportId.value > 0) {
    void router.replace({ name: 'reports' })
  }
}

function retryDecision() {
  const id = routeReportId.value || inspectedReport.value?.id
  if (id) void loadDecision(id)
}
</script>

<template>
  <section class="page-narrow stack">
    <header class="report-head">
      <div class="report-head__titles">
        <h1 class="section-title">我的举报</h1>
        <p class="page-subtitle">提交举报后将由校园管理员核实处理，结案后可在此查看处分决定与处理说明。</p>
      </div>

      <nav class="report-tabs" role="tablist" aria-label="举报状态筛选">
        <button
          type="button"
          role="tab"
          class="report-tab"
          :class="{ 'is-active': !status }"
          :aria-selected="!status"
          @click="selectStatus(undefined)"
        >
          全部举报
        </button>
        <button
          v-for="(label, value) in reportStatuses"
          :key="value"
          type="button"
          role="tab"
          class="report-tab"
          :class="{ 'is-active': status === value }"
          :aria-selected="status === value"
          @click="selectStatus(value as Query<'mine'>['status'])"
        >
          {{ label }}
        </button>
      </nav>
    </header>

    <section class="paper-list">
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无举报记录" @retry="reload">
        <article v-for="row in data?.items ?? []" :key="row.id" class="paper-list__row report-row">
          <div class="report-row__main">
            <div class="report-row__head">
              <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
              <DisplayLabel :value="row.status" :labels="reportStatuses" />
              <strong class="report-row__reason">{{ row.reason || '违规举报' }}</strong>
            </div>

            <p v-if="row.targetSummary" class="report-row__target">
              <span class="muted">对象摘要：</span>{{ row.targetSummary }}
            </p>

            <p v-if="row.description" class="report-row__desc">{{ row.description }}</p>

            <div class="report-row__meta tabular">
              <router-link
                v-if="targetLink(row.targetType, row.targetId)"
                class="action-link"
                :to="targetLink(row.targetType, row.targetId)!"
              >
                查看原对象 <ExternalLink :size="12" aria-hidden="true" />
              </router-link>
              <span v-if="row.createdAt" class="muted">提交于 {{ formatDateTime(row.createdAt) }}</span>
            </div>
          </div>

          <div class="report-row__side">
            <button type="button" class="quiet-control" @click="openDetail(row)">
              {{ row.status === 'PENDING' ? '查看详情' : '详情与决定' }}
              <ArrowRight :size="13" aria-hidden="true" />
            </button>
          </div>
        </article>
      </LoadState>
    </section>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />

    <el-dialog
      :model-value="dialogOpen"
      append-to-body
      :title="shouldShowDecision ? '举报详情与处理决定' : '举报详情'"
      width="min(92vw, 580px)"
      @update:model-value="open => { if (!open) closeDetail() }"
    >
      <div class="stack">
        <el-descriptions v-if="activeReport" :column="1" border>
          <el-descriptions-item label="举报对象">
            <div class="actions">
              <DisplayLabel :value="activeReport.targetType" :labels="reportTargets" :dot="false" />
              <span v-if="activeReport.targetSummary">{{ activeReport.targetSummary }}</span>
              <router-link
                v-if="targetLink(activeReport.targetType, activeReport.targetId)"
                class="action-link"
                :to="targetLink(activeReport.targetType, activeReport.targetId)!"
                @click="closeDetail"
              >
                前往查看 <ExternalLink :size="12" aria-hidden="true" />
              </router-link>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <DisplayLabel :value="activeReport.status" :labels="reportStatuses" />
          </el-descriptions-item>
          <el-descriptions-item v-if="activeReport.createdAt" label="提交时间">
            <span class="tabular">{{ formatDateTime(activeReport.createdAt) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="举报原因">{{ activeReport.reason || '—' }}</el-descriptions-item>
          <el-descriptions-item label="情况说明">
            <div class="preserve-lines">{{ activeReport.description || '—' }}</div>
          </el-descriptions-item>
        </el-descriptions>

        <template v-if="shouldShowDecision">
          <h3 class="decision-heading">处理决定</h3>
          <LoadState
            :loading="decision.loading.value"
            :error="decision.error.value"
            :empty="!decision.data.value"
            @retry="retryDecision"
          >
            <el-descriptions v-if="decision.data.value" :column="1" border>
              <el-descriptions-item v-if="!activeReport && decision.data.value.targetType" label="举报对象">
                <div class="actions">
                  <DisplayLabel :value="decision.data.value.targetType" :labels="reportTargets" :dot="false" />
                  <router-link
                    v-if="targetLink(decision.data.value.targetType, decision.data.value.targetId)"
                    class="action-link"
                    :to="targetLink(decision.data.value.targetType, decision.data.value.targetId)!"
                    @click="closeDetail"
                  >
                    前往查看 <ExternalLink :size="12" aria-hidden="true" />
                  </router-link>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="处理结果">
                <DisplayLabel :value="decision.data.value.action" :labels="moderationActions" />
              </el-descriptions-item>
              <el-descriptions-item v-if="decision.data.value.severity" label="处分程度">
                <DisplayLabel :value="decision.data.value.severity" :labels="reportSeverities" />
              </el-descriptions-item>
              <el-descriptions-item v-if="decision.data.value.creditDeducted" label="扣减信用">
                <span class="tabular">-{{ decision.data.value.creditDeducted }} 分</span>
              </el-descriptions-item>
              <el-descriptions-item v-if="decision.data.value.accountDisabled" label="账户状态">
                <span class="cb-badge cb-badge--danger">已禁用</span>
              </el-descriptions-item>
              <el-descriptions-item label="处理说明">
                <div class="preserve-lines">{{ decision.data.value.decisionNote || '—' }}</div>
              </el-descriptions-item>
              <el-descriptions-item v-if="decision.data.value.handledAt" label="处理时间">
                <span class="tabular">{{ formatDateTime(decision.data.value.handledAt) }}</span>
              </el-descriptions-item>
            </el-descriptions>
          </LoadState>
        </template>
      </div>
    </el-dialog>
  </section>
</template>

<style scoped>
.report-head {
  display: grid;
  gap: 14px;
}

.report-head__titles {
  display: grid;
  gap: 4px;
}

.report-tabs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  border-bottom: 1px solid var(--color-border);
}

.report-tab {
  position: relative;
  padding: 9px 14px;
  border: 0;
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: color var(--transition-fast);
}

.report-tab:hover {
  color: var(--color-text);
}

.report-tab.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

.report-tab.is-active::after {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -1px;
  height: 2px;
  background: var(--color-brand);
}

.report-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 20px;
}

.report-row__main {
  display: grid;
  gap: 6px;
  min-width: 0;
  flex: 1 1 360px;
}

.report-row__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.report-row__reason {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.report-row__target {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.report-row__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.55;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.report-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 16px;
  font-size: var(--font-size-xs);
}

.report-row__side {
  flex-shrink: 0;
}

.decision-heading {
  margin: 4px 0 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--color-text);
}
</style>
