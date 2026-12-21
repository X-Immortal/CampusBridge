<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, nextTick, ref, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useBrowsing } from '@/stores/browsing'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Maximize2, Search } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { useTaskRecords, type TaskBoard } from '@/composables/task/useTaskRecords'
import { useTaskOverviewStore } from '@/stores/task-overview'
import EmptyState from '@/components/shared/EmptyState.vue'
import LoadState from '@/components/shared/LoadState.vue'
import ResizableColumns from '@/components/shared/ResizableColumns.vue'
import TaskEmptyOverview from '@/components/task/TaskEmptyOverview.vue'
import TaskDetail from '@/components/task/TaskDetail.vue'
import TaskPublisher from '@/components/task/TaskPublisher.vue'
import TaskDraftRow from '@/components/task/TaskDraftRow.vue'
import TaskWorkRow from '@/components/task/TaskWorkRow.vue'
import { draftRecordQuery, recordSelection, selectedRecord, taskRecordQuery, type TaskRecord } from '@/composables/task/taskOverview'

const boards = [
  { key: 'overview', label: '待我处理' },
  { key: 'published', label: '我发布的' },
  { key: 'accepted', label: '我参与的' },
  { key: 'drafts', label: '草稿箱' }
] as const

const route = useRoute()
const router = useRouter()

const overview = useTaskOverviewStore()
const board = computed<TaskBoard>(() => {
  const raw = route.query.board
  if (raw === 'applications') return 'applications'
  if (raw === 'history') return route.query.role === 'REQUESTER' ? 'published' : 'accepted'
  if (raw === 'accepted' && route.query.status === 'APPLYING') return 'applications'
  return boards.find(item => item.key === raw)?.key ?? (route.query.q || route.query.status || route.query.sort ? 'published' : 'overview')
})
const {
  records, rows, loading, error, reload, page, filter, filtered, searchText, statuses, status, sorts, sort, needsVerification
} = useTaskRecords(board)
const emptyLabels: Record<TaskBoard, string> = {
  published: '还没有发布过任务',
  applications: '还没有申请过任务',
  accepted: '还没有接过任务',
  drafts: '还没有草稿',
  overview: '暂无待处理任务'
}
const emptyText = computed(() => filtered.value ? '没有符合条件的记录' : emptyLabels[board.value])
const searchHint = computed(() => {
  if (board.value === 'applications') return '搜索任务或申请留言'
  return board.value === 'drafts' ? '搜索草稿' : '搜索任务'
})

const { wide } = storeToRefs(useBrowsing())

const selection = computed(() => board.value === 'drafts' ? undefined : recordSelection(route.query))
const current = computed(() => selectedRecord(rows.value, route.query))
const drafts = computed(() => records.value?.kind === 'drafts' ? records.value.result.items : undefined)
const draftId = computed(() => board.value === 'drafts' ? recordSelection(route.query, 'draft') : undefined)
const savedDraft = shallowRef<Schema<'TaskDraftView'>>()
const listedDraft = computed(() => drafts.value?.find(item => item.id && item.id === draftId.value))
// 保存可能改变排序或让标题不再命中搜索，编辑区仍停留在刚保存的草稿上。
const draft = computed(() => listedDraft.value ?? (draftId.value && savedDraft.value?.id === draftId.value ? savedDraft.value : undefined))
const split = computed(() => wide.value && !needsVerification.value)
const empty = computed(() => records.value && !records.value.result.items?.length)
const emptyOverview = computed(() => board.value === 'overview' && records.value && !error.value &&
  !records.value.result.total && !rows.value.length && !selection.value)

function destination(row: TaskRecord) {
  return wide.value
    ? { name: 'my-tasks', query: taskRecordQuery(route.query, row) }
    : { name: 'task-detail', params: { taskId: row.item.taskId } }
}

// 首次选中后把任务编号留在地址里，待办刷新或移出列表时仍能看到处理结果。
watch([rows, wide, selection], ([items, desktopView, taskId]) => {
  if (desktopView && !taskId && items[0]?.item.taskId && route.name === 'my-tasks') {
    void router.replace(destination(items[0]))
  }
}, { flush: 'post' })

watch([drafts, wide, draftId], ([items, desktopView, id]) => {
  if (id !== savedDraft.value?.id) savedDraft.value = undefined
  if (!items || route.name !== 'my-tasks' || draft.value || (!items.length && page.value > 1)) return
  const first = items[0]?.id
  if (desktopView && first) void router.replace({ query: draftRecordQuery(route.query, first) })
  else if (id) void router.replace({ query: taskRecordQuery(route.query) })
}, { flush: 'post' })

function refreshDrafts(saved?: Schema<'TaskDraftView'>) {
  savedDraft.value = saved
  void reload()
}

async function openCopy(copy: Schema<'TaskDraftView'>) {
  if (!copy.id) return
  const sameList = !filtered.value && page.value === 1 && sort.value === 'NEWEST'
  savedDraft.value = copy
  await router.replace({ query: draftRecordQuery({}, copy.id) })
  if (sameList) await reload()
}

const list = ref<HTMLElement>()
const detail = ref<HTMLElement>()
let savedList = router.options.history.state.taskListTop
let savedDetail = router.options.history.state.taskDetailTop

// 保存会按编辑时间重新排序，左栏跟随当前草稿，右栏保留编辑位置。
watch(listedDraft, item => {
  if (!item || !wide.value || !list.value || savedList !== undefined) return
  if (item === drafts.value?.[0]) list.value.scrollTop = 0
  else list.value.querySelector('.selected')?.scrollIntoView({ block: 'nearest' })
}, { flush: 'post' })

onBeforeRouteLeave(() => {
  if (window.history.state?.current !== route.fullPath) return
  window.history.replaceState({
    ...window.history.state, taskListTop: wide.value ? list.value?.scrollTop : window.scrollY,
    taskDetailTop: detail.value?.scrollTop
  }, '')
})
watch(records, (data, old) => {
  if (old || !data) return
  if (wide.value && list.value) {
    list.value.scrollTop = Number(savedList) || 0
    if (savedList === undefined) list.value.querySelector('.selected')?.scrollIntoView({ block: 'nearest' })
  } else if (!wide.value) {
    window.scrollTo(0, Number(savedList) || 0)
  }
  savedList = undefined
}, { flush: 'post' })

async function restoreDetail() {
  if (!detail.value || savedDetail === undefined) return
  await nextTick()
  if (detail.value) detail.value.scrollTop = Number(savedDetail) || 0
  savedDetail = undefined
}

function selectBoard(next: TaskBoard) {
  if (board.value === next) return
  void router.replace({ query: { board: next === 'overview' ? undefined : next } })
}

watch(draft, restoreDetail, { flush: 'post' })
</script>

<template>
  <section class="task-workspace" aria-label="我的任务">
    <nav class="task-menu" aria-label="任务栏目">
      <button
        v-for="item in boards"
        :key="item.key"
        type="button"
        :aria-current="(board === 'applications' ? 'accepted' : board) === item.key ? 'page' : undefined"
        @click="selectBoard(item.key)"
      >
        {{ item.label }} <span v-if="item.key === 'overview' && overview.pending" class="tabular">{{ overview.pending }}</span>
      </button>
      <BrowseLink v-if="wide && selection" class="separate" :to="{ name: 'task-detail', params: { taskId: selection } }">
        <Maximize2 :size="14" />打开任务详情
      </BrowseLink>
    </nav>

    <TaskEmptyOverview v-if="emptyOverview" />
    <ResizableColumns v-else class="workspace-body" :disabled="!split" name="tasks" label="调整任务列表宽度"
      :min="280" :initial="317" :max="400" :reserve="520">
      <div v-show="wide || (!selection && !draft)" ref="list" class="work-list" role="region" aria-label="任务列表">
        <header v-if="board !== 'overview' && !needsVerification" class="work-head">
          <form class="work-filters" role="search" @submit.prevent="filter('q', searchText)">
            <el-input v-model="searchText" clearable :placeholder="searchHint" :aria-label="searchHint" @clear="filter('q', '')">
              <template #prefix><button type="submit" aria-label="搜索"><Search :size="16" /></button></template>
            </el-input>
            <el-select v-if="statuses" :model-value="status || ''" placeholder="全部状态" aria-label="按状态筛选" @change="filter('status', $event)">
              <el-option label="全部状态" value="" />
              <el-option v-for="(label, value) in statuses" :key="value" :label="label" :value="value" />
            </el-select>
            <span v-else class="draft-count">{{ records ? records.result.total + ' 份草稿' : '' }}</span>
            <el-select class="sort" :model-value="sort" aria-label="排序方式" @change="filter('sort', $event)">
              <el-option v-for="(label, value) in sorts" :key="value" :label="label" :value="value" />
            </el-select>
          </form>
          <div v-if="board === 'accepted' || board === 'applications'" class="segment-group" role="group" aria-label="参与记录">
            <button type="button" class="segment-btn" :class="{ 'is-active': board === 'accepted' }"
              :aria-pressed="board === 'accepted'" @click="selectBoard('accepted')">接单记录</button>
            <button type="button" class="segment-btn" :class="{ 'is-active': board === 'applications' }"
              :aria-pressed="board === 'applications'" @click="selectBoard('applications')">申请记录</button>
          </div>
        </header>

        <section v-if="needsVerification" class="verify-prompt">
          <span>完成校园实名后可以保存草稿和发布任务。</span>
          <router-link :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }">
            <el-button type="primary" size="small">去实名</el-button>
          </router-link>
        </section>

        <template v-else>
          <LoadState skeleton="list" :loading="loading && !records" :error="error" :empty="empty && (!split || !!selection || !!draft)"
            :empty-text="emptyText" :illustration="split ? undefined : 'boat'" @retry="reload">
            <template #empty>
              <router-link v-if="filtered" class="action-link" replace :to="{ query: { board } }">清除筛选</router-link>
              <router-link v-else-if="board === 'drafts' || board === 'published'" class="action-link" :to="{ name: 'task-publish' }">发布任务</router-link>
              <router-link v-else-if="!selection" class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去找任务</router-link>
            </template>
            <template v-if="drafts">
              <TaskDraftRow v-for="item in drafts" :key="item.id" :draft="item" :wide="wide" :selected="item === draft" />
            </template>
            <template v-else>
              <TaskWorkRow v-for="row in rows" :key="row.application?.id ?? row.item.taskId"
                :to="destination(row)" :replace="wide" :record="row" :selected="current === row" />
            </template>
          </LoadState>
          <el-pagination v-if="!error && (records?.result.total ?? 0) > (records?.result.size ?? 12)"
            v-model:current-page="page" size="small" layout="prev, pager, next" :pager-count="5"
            :total="records?.result.total" :page-size="records?.result.size" />
        </template>
      </div>

      <EmptyState v-if="split && empty && !selection && !draft && !error" class="no-results" :text="emptyText" illustration="boat">
        <template #action>
          <router-link v-if="filtered" class="action-link" replace :to="{ query: { board } }">清除筛选</router-link>
          <router-link v-else-if="board === 'published' || board === 'drafts'" class="action-link" :to="{ name: 'task-publish' }">发布任务</router-link>
          <div v-else class="actions">
            <router-link v-if="board === 'accepted'" class="action-link" replace :to="{ query: { board: 'applications' } }">查看申请记录</router-link>
            <router-link class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去找任务</router-link>
          </div>
        </template>
      </EmptyState>
      <div v-if="draft" :key="draft.id" ref="detail" class="draft-pane" role="region" aria-label="编辑草稿">
        <router-link v-if="!wide" class="crumb-back" replace :to="{ query: taskRecordQuery(route.query) }">
          <ArrowLeft :size="15" />返回列表
        </router-link>
        <div v-if="wide && !listedDraft && !loading && !error" class="retained">
          <span>这份草稿已不在当前列表中</span>
          <router-link class="action-link" replace :to="{ query: taskRecordQuery(route.query) }">返回列表</router-link>
        </div>
        <TaskPublisher :draft="draft" :refreshing="loading" @changed="refreshDrafts" @copied="openCopy" />
      </div>
      <div v-else-if="selection" :key="selection" ref="detail" class="detail-pane" role="region" aria-label="任务详情">
        <router-link v-if="!wide" class="crumb-back" replace :to="{ query: taskRecordQuery(route.query) }">
          <ArrowLeft :size="15" />返回列表
        </router-link>
        <div v-if="wide && records && !current && !error" class="retained">
          <span>{{ board === 'overview' ? '这项任务已不在待办中' : '这项任务已不在当前列表中' }}</span>
          <router-link class="action-link" replace :to="{ query: taskRecordQuery(route.query, rows[0]) }">
            {{ rows.length ? (board === 'overview' ? '处理下一项' : '查看第一条') : '返回列表' }}
          </router-link>
        </div>
        <TaskDetail :task-id="selection" embedded @loaded="restoreDetail" />
      </div>
    </ResizableColumns>
  </section>
</template>

<style scoped>
.task-workspace {
  --task-selection: #f2e9f6;
  display: grid;
  grid-template-rows: auto minmax(0, 1fr);
  flex: 1;
  min-height: 0;
  border-radius: inherit;
}
.task-menu {
  display: flex;
  align-items: stretch;
  gap: 26px;
  padding: 0 26px;
  min-height: 59px;
  border-bottom: 1px solid var(--color-divider);
}
.task-menu button, .separate {
  border: 0;
  padding: 2px 2px 0;
  background: transparent;
  font: inherit;
  border-bottom: 2px solid transparent;
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-secondary);
  cursor: pointer;
}
.task-menu button:hover, .separate:hover { color: var(--color-brand); }
.task-menu button[aria-current] { border-bottom-color: var(--color-brand); color: var(--color-brand); font-weight: 650; }
.separate { margin-left: auto; color: var(--color-text-muted); font-size: var(--font-size-sm); }
.workspace-body, .work-list, .detail-pane, .draft-pane { min-height: 0; min-width: 0; }
.workspace-body { display: grid; grid-template-rows: minmax(0, 1fr); }
.is-split { grid-template-columns: var(--pane-width) minmax(0, 1fr); }
.draft-pane, .detail-pane, .work-list { overflow: auto; overscroll-behavior: contain; }
.detail-pane { padding: 28px 24px 28px 32px; scrollbar-gutter: stable; }
.draft-pane { display: flex; flex-direction: column; padding: 22px 24px 0 32px; scrollbar-gutter: stable; scroll-padding-block: 16px 86px; }
.work-list { padding: 22px var(--task-gutter); }
.no-results, .workspace-body:not(.is-split) .verify-prompt { margin: auto; text-align: center; color: var(--color-text-secondary); }
.workspace-body:not(.is-split) .work-list { display: flex; flex-direction: column; }
.workspace-body:not(.is-split) .work-list :deep(.load-empty) { margin: auto; padding-bottom: 10%; }
:is(.work-list, .no-results) :deep(.empty-state__text) { color: var(--color-text-secondary); font-size: var(--font-size-base); }
.is-split .work-list {
  padding: 12px 10px; background: var(--color-surface-subtle);
}
.is-split .work-list :deep(.load-empty) { background: transparent; }
.is-split .work-list :deep(.work-row + .work-row) { margin-top: 6px; }
.work-list :deep(.el-pagination) { justify-content: center; }
.verify-prompt, .retained { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; }
.retained { margin-bottom: 20px; padding-bottom: 12px; border-bottom: 1px solid var(--color-divider); color: var(--color-text-muted); font-size: var(--font-size-sm); }
.work-head { display: grid; gap: 8px; margin: 4px 4px 12px; }
.work-filters { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 12px; align-items: center; }
.work-filters button { display: flex; padding: 0; border: 0; background: none; color: inherit; }
.work-filters .el-input { grid-column: 1 / -1; }
.work-filters :deep(.el-input__wrapper) { min-height: 34px; background-color: var(--color-surface-muted); }
.work-filters :deep(.el-input__wrapper:not(.is-focus)), .work-filters :deep(.el-select__wrapper:not(.is-focused)) { box-shadow: none; }
.work-filters :deep(.el-select__wrapper) { background: transparent; min-height: 25px; padding: 2px 5px; font-size: .8125rem; }
.work-filters :deep(.el-select__wrapper:hover) { background: var(--color-surface-muted); }
.sort :deep(.el-select__placeholder) { text-align: right; }
.draft-count { padding-left: 5px; color: var(--color-text-muted); font-size: .8125rem; }
.work-head .segment-group { border-color: transparent; }
.work-head .segment-btn { flex: 1; font-size: .8125rem; }
.work-head .segment-btn:not(.is-active) { font-weight: 400; }
@media (max-width: 880px) {
  .task-workspace { display: flex; flex-direction: column; flex: 1 0 auto; }
  .workspace-body { display: flex; flex-direction: column; flex: 1; }
  .work-list, .empty-overview { flex: 1; }
  .task-menu { min-height: 50px; padding: 0 14px; gap: clamp(10px, 4vw, 24px); }
  .task-menu button { padding-inline: 0; font-size: var(--font-size-sm); gap: 3px; }
  .work-list, .detail-pane, .draft-pane { padding: 12px 14px 20px; overflow: visible; scrollbar-gutter: auto; }
  .detail-pane .crumb-back, .draft-pane .crumb-back { margin-bottom: 14px; }
  .work-filters :deep(.el-select__wrapper), .work-head .segment-group { min-height: 36px; }
  .work-head .segment-btn { height: 100%; }
}
@media (max-width: 400px) {
  .task-menu { gap: 6px; justify-content: space-between; padding-inline: 12px; }
}
</style>
