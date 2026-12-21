<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowUpRight, ChevronDown, ClipboardList, FileText, Mail, MessageSquare, UserRound } from '@lucide/vue'
import { listMyReports } from '@/api/report'
import type { Schema } from '@/api/types'
import MyShell from '@/components/account/MyShell.vue'
import ReportResult from '@/components/report/ReportResult.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { formatRecordTime } from '@/composables/presentation'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { useRequest } from '@/composables/useRequest'
import { myReportStatuses, reportTargets } from '@/constants/governance'

type MyReport = Schema<'MyReport'>
type Status = keyof typeof myReportStatuses

const icons = { POST: FileText, TASK: ClipboardList, USER: UserRound, REPLY: MessageSquare, MESSAGE: Mail }
const route = useRoute()
const router = useRouter()
const status = useQueryChoice('status', Object.keys(myReportStatuses) as Status[])
const page = computed(() => {
  const value = Number(route.query.page)
  return Number.isSafeInteger(value) && value > 0 ? value : 1
})
const notificationId = computed(() => Number(route.params.reportId) || 0)
const expandedId = computed(() => notificationId.value || Number(route.query.expanded) || 0)

const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listMyReports>>>()
const reload = () => load(() => listMyReports({ status: status.value, page: page.value }))
watch([status, page], reload, { immediate: true })

function sourceLink({ targetType, targetId, status }: MyReport) {
  if (!targetId) return
  if (targetType === 'POST' && status !== 'PUNISHED') {
    return { label: '查看原帖', to: { name: 'post-detail', params: { postId: targetId } } }
  }
  if (targetType === 'TASK') return { label: '查看任务', to: { name: 'task-detail', params: { taskId: targetId } } }
  if (targetType === 'USER') return { label: '查看主页', to: { name: 'user-profile', params: { userId: targetId } } }
}

const reports = computed(() => (data.value?.items ?? []).map(row => {
  const source = sourceLink(row)
  const expandable = Boolean(row.id && (row.status !== 'PENDING' || row.description || source))
  return { ...row, source, expandable }
}))

// 通知也会发送给被处分人，处理结果可能不在当前用户的举报列表中。
const standalone = computed(() => notificationId.value > 0 && !loading.value &&
  (Boolean(error.value) || !reports.value.some(row => row.id === notificationId.value)))

function showList(filter?: Status, current = 1, expanded?: number) {
  void router.replace({ name: 'reports', query: { status: filter, page: current > 1 ? current : undefined, expanded } })
}

watch([notificationId, loading], ([id, pending]) => {
  if (id && !pending) document.getElementById('report-' + id)?.scrollIntoView({ block: 'nearest' })
}, { flush: 'post' })
</script>

<template>
  <MyShell>
    <h1 class="mine-head__title">我的举报</h1>
    <div class="mine-chips" role="group" aria-label="按举报状态筛选">
      <button type="button" class="filter-chip" :class="{ 'is-active': !status }" :aria-pressed="!status" @click="showList()">
        全部
      </button>
      <button
        v-for="(label, value) in myReportStatuses"
        :key="value"
        type="button"
        class="filter-chip"
        :class="{ 'is-active': status === value }"
        :aria-pressed="status === value"
        @click="showList(value)"
      >
        {{ label }}
      </button>
    </div>
    <section class="reports" aria-label="举报记录">
      <div v-if="standalone" class="report-detail report-detail--standalone">
        <header>
          <strong>处理结果</strong>
          <button type="button" class="action-link" @click="showList(status, page)">收起</button>
        </header>
        <ReportResult :report-id="notificationId" standalone />
      </div>
      <LoadState skeleton="list"
        :loading="loading" :error="error" :empty="!reports.length && !standalone" illustration="boat"
        :empty-text="status ? '暂无符合条件的举报' : '暂无举报记录'" @retry="reload"
      >
        <article v-for="row in reports" :id="'report-' + row.id" :key="row.id" class="report">
          <button
            type="button"
            class="report-summary"
            :disabled="!row.expandable"
            :aria-expanded="row.expandable ? expandedId === row.id : undefined"
            @click="showList(status, page, expandedId === row.id ? undefined : row.id)"
          >
            <span class="report-meta">
              <span v-if="row.targetType">
                <component :is="icons[row.targetType]" :size="15" aria-hidden="true" />
                {{ reportTargets[row.targetType] }}
              </span>
              <time v-if="row.createdAt" class="tabular" :datetime="row.createdAt">{{ formatRecordTime(row.createdAt) }}</time>
            </span>
            <span class="report-state">
              <span v-if="row.status" :data-status="row.status">{{ myReportStatuses[row.status] }}</span>
              <ChevronDown v-if="row.expandable" :size="16" aria-hidden="true" />
            </span>
            <strong>{{ row.targetSummary || (row.targetType ? reportTargets[row.targetType] : '内容') + '举报' }}</strong>
            <span v-if="row.reason" class="report-reason"><span>举报原因</span>{{ row.reason }}</span>
          </button>
          <div v-if="row.expandable && row.id && expandedId === row.id" class="report-detail">
            <ReportResult v-if="row.status !== 'PENDING'" :report-id="row.id" />
            <div v-if="row.description || row.source">
              <header>
                <strong v-if="row.description">具体情况</strong>
                <BrowseLink v-if="row.source" class="action-link" :to="row.source.to">
                  {{ row.source.label }}<ArrowUpRight :size="14" aria-hidden="true" />
                </BrowseLink>
              </header>
              <p v-if="row.description" class="preserve-lines">{{ row.description }}</p>
            </div>
          </div>
        </article>
        <PagePagination
          :model-value="page" :total="data?.total" :size="data?.size" :pager-count="5"
          @update:model-value="showList(status, $event)"
        />
      </LoadState>
    </section>
  </MyShell>
</template>

<style scoped>
.filter-chip { border-radius: var(--radius-pill); padding: 5px 13px; font-size: 0.8125rem; }
.reports, .report + .report { border-top: 1px solid var(--color-border-soft); }
.report { scroll-margin-top: calc(var(--header-offset, 60px) + 12px); overflow-wrap: anywhere; }

.report-summary {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: start;
  gap: 6px 16px;
  width: 100%;
  padding: 18px 2px;
  text-align: left;
  color: var(--color-text);
  border: 0;
  background: transparent;
}
.report-summary:disabled { cursor: default; }
.report-summary strong {
  grid-column: 1 / -1;
  font-size: 1rem;
  font-weight: 650;
  line-height: 1.5;
}
.report-summary:enabled:is(:hover, :focus-visible) strong { color: var(--color-brand); }
.report-meta, .report-meta span, .report-state, .report-reason, .report-detail header {
  display: flex;
  align-items: center;
  gap: 12px;
}
.report-meta, .report-state {
  font-size: 0.8125rem;
  line-height: 22px;
  color: var(--color-text-muted);
}
.report-meta { flex-wrap: wrap; row-gap: 2px; }
.report-meta span { gap: 6px; }
.report-state span { font-weight: 500; color: var(--color-text-secondary); }
.report-state [data-status="PENDING"] { color: var(--color-warning-text); }
.report-state [data-status="PUNISHED"] { color: var(--color-success-text); }
.report-summary[aria-expanded="true"] .report-state svg { transform: rotate(180deg); }

.report-reason {
  grid-column: 1 / -1;
  align-items: baseline;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}
.report-reason span { flex-shrink: 0; color: var(--color-text-muted); font-size: 0.8125rem; }

.report-detail {
  display: grid;
  gap: 14px;
  margin-bottom: 18px;
  padding: 15px 18px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.7;
}
.report-detail--standalone { margin-top: 16px; }
.report-detail header { flex-wrap: wrap; font-size: 0.8125rem; }
.report-detail p { margin: 4px 0 0; }
.report-detail .action-link {
  margin-left: auto;
  border: 0;
  padding: 0;
  background: transparent;
  font-size: inherit;
  font-weight: 500;
}
.el-pagination { margin-top: 16px; }

@media (max-width: 540px) {
  .mine-chips { gap: 5px; }
  .filter-chip { font-size: var(--font-size-xs); padding-inline: clamp(5px, 5vw - 10px, 10px); }
  .report-summary { column-gap: 8px; padding-inline: 0; }
  .report-summary strong { font-size: var(--font-size-base); }
  .report-meta, .report-state { font-size: var(--font-size-xs); column-gap: 8px; }
  .report-detail { padding: 12px; gap: 11px; }
  .report-reason { gap: 9px; }
}
</style>
