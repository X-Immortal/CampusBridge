<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { ChevronDown, ChevronUp, ExternalLink, Flag } from '@lucide/vue'
import { getReportDecision, listMyReports } from '@/api/report'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useRequest } from '@/composables/useRequest'
import { moderationActions, reportSeverities, reportStatuses, reportTargets } from '@/constants/governance'

type MyReport = Schema<'MyReport'>
type DecisionResult = Awaited<ReturnType<typeof getReportDecision>>

const page = ref(1)
const status = ref<Query<'mine'>['status']>()
const route = useRoute()
const router = useRouter()
const routeReportId = computed(() => Number(route.params.reportId) || 0)
const expandedId = ref<number | null>(null)
const decisions = reactive<Record<number, { loading: boolean; error: string; data?: DecisionResult }>>({})

const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listMyReports>>>()
const routeDecision = useRequest<DecisionResult>()
const reload = () => load(() => listMyReports({ status: status.value, page: page.value }))

async function ensureDecision(id: number) {
  if (decisions[id]?.data || decisions[id]?.loading) return
  decisions[id] = { loading: true, error: '' }
  try {
    decisions[id] = { loading: false, error: '', data: await getReportDecision(id) }
  } catch (cause) {
    decisions[id] = { loading: false, error: cause instanceof Error ? cause.message : '加载失败' }
  }
}

watch(page, reload, { immediate: true })
watch(routeReportId, (id) => {
  if (id > 0) {
    expandedId.value = id
    void routeDecision.load(() => getReportDecision(id))
  }
}, { immediate: true })

const routeReportInList = computed(() =>
  routeReportId.value > 0 && Boolean(data.value?.items?.some(item => item.id === routeReportId.value))
)

function selectStatus(next?: Query<'mine'>['status']) {
  if (status.value === next) return
  status.value = next
  expandedId.value = null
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

function toggleExpand(row: MyReport) {
  if (!row.id) return
  if (expandedId.value === row.id) {
    expandedId.value = null
    return
  }
  expandedId.value = row.id
  if (row.status !== 'PENDING') {
    void ensureDecision(row.id)
  }
}
</script>

<template>
  <section class="reports-shell workspace-layout">
    <h1 class="sr-only">我的举报</h1>
    <aside class="browse-rail reports-rail" aria-label="举报状态筛选">
      <div class="side-panel-rail side-nav">
        <nav class="side-nav__section" role="tablist" aria-label="举报状态">
          <button
            type="button"
            role="tab"
            class="side-nav__item"
            :aria-selected="!status"
            :aria-pressed="!status"
            @click="selectStatus(undefined)"
          >
            <Flag :size="15" aria-hidden="true" />
            <span>全部举报</span>
          </button>
          <button
            v-for="(label, value) in reportStatuses"
            :key="value"
            type="button"
            role="tab"
            class="side-nav__item"
            :aria-selected="status === value"
            :aria-pressed="status === value"
            @click="selectStatus(value as Query<'mine'>['status'])"
          >
            <span>{{ label }}</span>
          </button>
        </nav>
      </div>
    </aside>

    <div class="stack reports-main">
      <section v-if="routeReportId > 0 && !routeReportInList" class="paper-surface route-decision-card">
        <header class="route-decision-card__head">
          <strong>举报 #{{ routeReportId }} 处理结果</strong>
          <router-link class="crumb-link" :to="{ name: 'reports' }">收起</router-link>
        </header>
        <LoadState
          :loading="routeDecision.loading.value"
          :error="routeDecision.error.value"
          :empty="!routeDecision.data.value"
          @retry="() => routeDecision.load(() => getReportDecision(routeReportId))"
        >
          <dl v-if="routeDecision.data.value" class="decision-grid">
            <div>
              <dt>处理结果</dt>
              <dd><DisplayLabel :value="routeDecision.data.value.action" :labels="moderationActions" /></dd>
            </div>
            <div v-if="routeDecision.data.value.severity">
              <dt>处分程度</dt>
              <dd><DisplayLabel :value="routeDecision.data.value.severity" :labels="reportSeverities" /></dd>
            </div>
            <div v-if="routeDecision.data.value.creditDeducted">
              <dt>扣减信用</dt>
              <dd class="tabular">-{{ routeDecision.data.value.creditDeducted }} 分</dd>
            </div>
            <div v-if="routeDecision.data.value.handledAt">
              <dt>处理时间</dt>
              <dd class="tabular">{{ formatDateTime(routeDecision.data.value.handledAt) }}</dd>
            </div>
            <div v-if="routeDecision.data.value.decisionNote" class="decision-grid__full">
              <dt>处理说明</dt>
              <dd class="preserve-lines">{{ routeDecision.data.value.decisionNote }}</dd>
            </div>
          </dl>
        </LoadState>
      </section>

      <section class="paper-list">
        <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无举报记录" @retry="reload">
          <article v-for="row in data?.items ?? []" :key="row.id" class="paper-list__row report-row">
            <div class="report-row__summary">
              <div class="report-row__main">
                <div class="report-row__head">
                  <DisplayLabel :value="row.targetType" :labels="reportTargets" :dot="false" />
                  <DisplayLabel :value="row.status" :labels="reportStatuses" />
                  <strong class="report-row__reason">{{ row.reason || '违规举报' }}</strong>
                </div>

                <p v-if="row.targetSummary" class="report-row__target">{{ row.targetSummary }}</p>
                <p v-if="row.description && expandedId !== row.id" class="report-row__desc">{{ row.description }}</p>

                <div class="report-row__meta tabular">
                  <router-link
                    v-if="targetLink(row.targetType, row.targetId)"
                    class="action-link"
                    :to="targetLink(row.targetType, row.targetId)!"
                  >
                    查看原对象 <ExternalLink :size="12" aria-hidden="true" />
                  </router-link>
                  <span v-if="row.createdAt" class="muted">{{ formatDateTime(row.createdAt) }}</span>
                </div>
              </div>

              <button type="button" class="quiet-control report-toggle" @click="toggleExpand(row)">
                <span>{{ expandedId === row.id ? '收起' : row.status === 'PENDING' ? '展开说明' : '处理决定' }}</span>
                <ChevronUp v-if="expandedId === row.id" :size="14" aria-hidden="true" />
                <ChevronDown v-else :size="14" aria-hidden="true" />
              </button>
            </div>

            <div v-if="expandedId === row.id" class="report-inline-detail">
              <div v-if="row.description" class="report-inline-block">
                <span class="report-inline-block__label">补充说明</span>
                <p class="preserve-lines report-inline-block__text">{{ row.description }}</p>
              </div>

              <div v-if="row.status !== 'PENDING' && row.id" class="report-inline-block">
                <span class="report-inline-block__label">处理决定</span>
                <LoadState
                  :loading="Boolean(decisions[row.id]?.loading)"
                  :error="decisions[row.id]?.error"
                  :empty="!decisions[row.id]?.data"
                  @retry="ensureDecision(row.id)"
                >
                  <dl v-if="decisions[row.id]?.data" class="decision-grid">
                    <div>
                      <dt>结果</dt>
                      <dd><DisplayLabel :value="decisions[row.id].data!.action" :labels="moderationActions" /></dd>
                    </div>
                    <div v-if="decisions[row.id].data!.severity">
                      <dt>程度</dt>
                      <dd><DisplayLabel :value="decisions[row.id].data!.severity" :labels="reportSeverities" /></dd>
                    </div>
                    <div v-if="decisions[row.id].data!.creditDeducted">
                      <dt>扣减信用</dt>
                      <dd class="tabular">-{{ decisions[row.id].data!.creditDeducted }} 分</dd>
                    </div>
                    <div v-if="decisions[row.id].data!.accountDisabled">
                      <dt>账号</dt>
                      <dd><span class="cb-badge cb-badge--danger">已禁用</span></dd>
                    </div>
                    <div v-if="decisions[row.id].data!.handledAt">
                      <dt>处理时间</dt>
                      <dd class="tabular">{{ formatDateTime(decisions[row.id].data!.handledAt) }}</dd>
                    </div>
                    <div v-if="decisions[row.id].data!.decisionNote" class="decision-grid__full">
                      <dt>说明</dt>
                      <dd class="preserve-lines">{{ decisions[row.id].data!.decisionNote }}</dd>
                    </div>
                  </dl>
                </LoadState>
              </div>
            </div>
          </article>
        </LoadState>
      </section>

      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </div>
  </section>
</template>

<style scoped>
.reports-shell {
  width: min(100%, 1120px);
  margin-inline: auto;
}

.reports-main {
  min-width: 0;
}

.route-decision-card {
  display: grid;
  gap: 12px;
  padding: 16px 20px;
}

.route-decision-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.report-row {
  display: grid;
  gap: 10px;
}

.report-row__summary {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px 20px;
}

.report-row__main {
  display: grid;
  gap: 5px;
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
  color: var(--color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.report-row__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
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

.report-toggle {
  flex-shrink: 0;
  min-height: 30px;
  padding: 4px 10px;
  font-size: var(--font-size-xs);
}

.report-inline-detail {
  display: grid;
  gap: 12px;
  padding: 12px 14px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
}

.report-inline-block {
  display: grid;
  gap: 6px;
}

.report-inline-block__label {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.report-inline-block__text {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  line-height: 1.6;
}

.decision-grid {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 10px 18px;
}

.decision-grid > div {
  display: grid;
  gap: 3px;
}

.decision-grid__full {
  grid-column: 1 / -1;
}

.decision-grid dt {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.decision-grid dd {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

@media (max-width: 860px) {
  .reports-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .reports-rail .side-nav__item {
    width: auto;
    padding: 6px 12px;
  }
}
</style>
