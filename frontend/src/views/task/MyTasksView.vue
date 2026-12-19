<script setup lang="ts">
import { computed, nextTick, onScopeDispose, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowLeft, Maximize2, Search } from '@lucide/vue'
import { useTaskRecords, type TaskBoard } from '@/composables/task/useTaskRecords'
import { deleteTaskDraft } from '@/api/task'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { useTaskOverviewStore } from '@/stores/task-overview'
import LoadState from '@/components/shared/LoadState.vue'
import TaskEmptyOverview from '@/components/task/TaskEmptyOverview.vue'
import TaskDetail from '@/components/task/TaskDetail.vue'
import TaskDraftRow from '@/components/task/TaskDraftRow.vue'
import TaskWorkRow from '@/components/task/TaskWorkRow.vue'
import { recordSelection, selectedRecord, taskRecordQuery, type TaskRecord } from '@/composables/task/taskOverview'

const boards = [
  { key: 'overview', label: '待我处理' },
  { key: 'published', label: '我发布的' },
  { key: 'accepted', label: '我参与的' },
  { key: 'drafts', label: '草稿箱' }
] as const

const route = useRoute()
const router = useRouter()
const { busy, run } = useAction()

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
  drafts: '还没有草稿，写不完的需求可以先存起来',
  overview: '暂无待处理任务'
}
const emptyText = computed(() => filtered.value ? '没有符合条件的记录' : emptyLabels[board.value])
const searchHint = computed(() => {
  if (board.value === 'applications') return '搜索任务或申请留言'
  return board.value === 'drafts' ? '搜索草稿标题或描述' : '搜索任务标题或描述'
})

const desktop = window.matchMedia('(min-width: 881px)')
const wide = ref(desktop.matches)
function resize() { wide.value = desktop.matches }
desktop.addEventListener('change', resize)
onScopeDispose(() => desktop.removeEventListener('change', resize))

const selection = computed(() => board.value === 'drafts' ? undefined : recordSelection(route.query))
const current = computed(() => selectedRecord(rows.value, route.query))
const split = computed(() => wide.value && board.value !== 'drafts' &&
  !!(selection.value || rows.value.length || filtered.value || (!records.value && loading.value)))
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

const list = ref<HTMLElement>()
const detail = ref<HTMLElement>()
let savedList = router.options.history.state.taskListTop
let savedDetail = router.options.history.state.taskDetailTop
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

async function removeDraft(draft: Schema<'TaskDraftView'>) {
  if (!draft.id) return
  try {
    await ElMessageBox.confirm('删除后无法恢复这份草稿。', '删除草稿', {
      type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  const id = draft.id
  await run(() => deleteTaskDraft(id, draft.draftVersion), '草稿已删除')
  await reload()
}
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
      <router-link v-if="wide && selection" class="separate" :to="{ name: 'task-detail', params: { taskId: selection } }">
        <Maximize2 :size="14" />单独查看
      </router-link>
    </nav>

    <TaskEmptyOverview v-if="emptyOverview" />
    <div v-else class="workspace-body" :class="{ split }">
      <div v-show="wide || !selection" ref="list" class="work-list" role="region" aria-label="任务列表">
        <header v-if="board !== 'overview' && !needsVerification" class="work-head">
          <el-radio-group v-if="board === 'accepted' || board === 'applications'" :model-value="board" aria-label="参与记录"
            @change="selectBoard($event === 'accepted' ? 'accepted' : 'applications')">
            <el-radio-button value="accepted">接单记录</el-radio-button>
            <el-radio-button value="applications">申请记录</el-radio-button>
          </el-radio-group>
          <form v-if="filtered || records?.result.total || !records" class="work-filters" role="search" @submit.prevent="filter('q', searchText)">
            <el-input v-model="searchText" clearable :placeholder="searchHint" :aria-label="searchHint" @clear="filter('q', '')">
              <template #prefix><button type="submit" aria-label="搜索"><Search :size="16" /></button></template>
            </el-input>
            <el-select v-if="statuses" :model-value="status || ''" placeholder="全部状态" aria-label="按状态筛选" @change="filter('status', $event)">
              <el-option label="全部状态" value="" />
              <el-option v-for="(label, value) in statuses" :key="value" :label="label" :value="value" />
            </el-select>
            <el-select :model-value="sort" aria-label="排序方式" @change="filter('sort', $event)">
              <el-option v-for="(label, value) in sorts" :key="value" :label="label" :value="value" />
            </el-select>
          </form>
        </header>

        <section v-if="needsVerification" class="verify-prompt">
          <span>完成校园实名认证后可保存和发布任务草稿。</span>
          <router-link :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }">
            <el-button type="primary" size="small">前往实名认证</el-button>
          </router-link>
        </section>

        <template v-else>
          <LoadState :loading="loading && !records" :error="error" :empty="!records?.result.items?.length && (!split || !!selection)" :empty-text="emptyText" @retry="reload">
            <template #empty>
              <router-link v-if="filtered" class="action-link" replace :to="{ query: { board } }">清除筛选</router-link>
              <router-link v-else-if="board === 'drafts'" class="action-link" :to="{ name: 'task-publish' }">去发布任务</router-link>
              <router-link v-else-if="!selection" class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去发现找任务</router-link>
            </template>
            <template v-if="records?.kind === 'drafts'">
              <TaskDraftRow v-for="draft in records.result.items" :key="draft.id" :draft="draft" :busy="busy" @remove="removeDraft(draft)" />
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

      <div v-if="split && records && !rows.length && !selection && !error" class="no-results">
        <p>{{ emptyText }}</p>
        <router-link class="action-link" replace :to="{ query: { board } }">清除筛选</router-link>
      </div>
      <div v-if="selection" :key="selection" ref="detail" class="detail-pane" role="region" aria-label="任务详情">
        <router-link v-if="!wide" class="crumb-back" replace :to="{ query: taskRecordQuery(route.query) }">
          <ArrowLeft :size="15" />返回列表
        </router-link>
        <div v-if="wide && records && !current && !error" class="retained">
          <span>{{ board === 'overview' ? '这件任务已不在待办中' : '这件任务已不在当前列表中' }}</span>
          <router-link class="action-link" replace :to="{ query: taskRecordQuery(route.query, rows[0]) }">
            {{ rows.length ? (board === 'overview' ? '处理下一件' : '查看第一条') : '返回列表' }}
          </router-link>
        </div>
        <TaskDetail :task-id="selection" embedded @loaded="restoreDetail" />
      </div>
    </div>
  </section>
</template>

<style scoped>
.task-workspace {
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
.workspace-body, .work-list, .detail-pane { min-height: 0; min-width: 0; }
.workspace-body { display: grid; grid-template-rows: minmax(0, 1fr); }
.split { grid-template-columns: 317px minmax(0, 1fr); }
.detail-pane, .work-list { overflow: auto; overscroll-behavior: contain; }
.detail-pane { padding: 28px 24px 28px 32px; scrollbar-gutter: stable; }
.work-list { padding: 22px var(--task-gutter); container-type: inline-size; }
.no-results, .workspace-body:not(.split) .verify-prompt { margin: auto; text-align: center; color: var(--color-text-secondary); }
.workspace-body:not(.split) .work-list { display: flex; flex-direction: column; }
.workspace-body:not(.split) .work-list :deep(.load-empty) { margin: auto; padding-bottom: 10%; }
.work-list :deep(.empty-state__text) { color: var(--color-text-secondary); font-size: var(--font-size-base); }
.split .work-list {
  padding: 12px 10px; background: var(--color-surface-subtle);
  border-right: 1px solid var(--color-divider);
}
.split .work-list :deep(.load-empty) { background: transparent; }
.split .work-list :deep(.work-row + .work-row) { margin-top: 6px; }
.work-list :deep(.el-pagination) { justify-content: center; }
.work-head, .work-filters, .verify-prompt, .retained { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.work-head, .verify-prompt, .retained { justify-content: space-between; }
.work-head { margin-bottom: 16px; }
.work-head:empty { display: none; }
.work-filters { flex: 1; justify-content: end; }
.work-filters .el-input { width: min(100%, 280px); }
.work-filters button { border: none; display: flex; background: none; padding: 0; color: inherit; }
.work-filters .el-select { width: 136px; }
.retained { margin-bottom: 20px; padding-bottom: 12px; border-bottom: 1px solid var(--color-divider); color: var(--color-text-muted); font-size: var(--font-size-sm); }
@container (max-width: 800px) {
  .work-head { display: grid; grid-template-columns: minmax(0,1fr); margin: 4px 4px 12px; }
  .work-filters { display: grid; grid-template-columns: minmax(0,1fr) minmax(0,1fr); gap: 8px; }
  .work-filters .el-input { grid-column: 1/-1; width: 100%; }
  .work-filters .el-select { width: 100%; }
  .work-head :deep(.el-radio-button) { flex: 1; }
  .work-head :deep(.el-radio-button__inner) { width: 100%; }
}
@media (max-width: 880px) {
  .task-workspace { display: flex; flex-direction: column; flex: 1 0 auto; }
  .workspace-body { display: flex; flex-direction: column; flex: 1; }
  .work-list, .empty-overview { flex: 1; }
  .task-menu { min-height: 50px; padding: 0 14px; gap: clamp(10px, 4vw, 24px); }
  .task-menu button { padding-inline: 0; font-size: var(--font-size-sm); gap: 3px; }
  .work-list, .detail-pane { padding: 12px 14px 20px; overflow: visible; scrollbar-gutter: auto; }
  .detail-pane .crumb-back { margin-bottom: 14px; }
}
@media (max-width: 400px) {
  .task-menu { gap: 6px; justify-content: space-between; padding-inline: 12px; }
}
</style>
