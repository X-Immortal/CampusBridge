<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ChevronRight, ClipboardList, Files, FileEdit, History, PanelsTopLeft, Search, Send, Trash2 } from '@lucide/vue'
import { useTaskRecords, type TaskBoard } from '@/composables/task/useTaskRecords'
import { deleteTaskDraft, withdrawApplication } from '@/api/task'
import type { Schema } from '@/api/types'
import { applicationStatuses, fulfillmentRoles, taskCategories, taskStatuses } from '@/constants/task'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction } from '@/composables/useRequest'
import EmptyState from '@/components/shared/EmptyState.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import TaskListRow from '@/components/task/TaskListRow.vue'
import TaskWorkRow from '@/components/task/TaskWorkRow.vue'
import TaskOverviewSection from '@/components/task/TaskOverviewSection.vue'
import { applicationDestination, historyItem, publishedItem } from '@/composables/task/taskOverview'
import TaskReward from '@/components/task/TaskReward.vue'

const boards = [
  { key: 'overview', icon: PanelsTopLeft, label: '概览' },
  { key: 'published', icon: Send, label: '我发布的' },
  { key: 'applications', icon: Files, label: '我申请的' },
  { key: 'accepted', icon: ClipboardList, label: '我接的' },
  { key: 'drafts', icon: FileEdit, label: '草稿箱' },
  { key: 'history', icon: History, label: '协作记录' }
] as const

const route = useRoute()
const router = useRouter()
const { busy, run } = useAction()

const board = computed<TaskBoard>(() => {
  const raw = route.query.board
  if (raw === 'accepted' && route.query.status === 'APPLYING') return 'applications'
  return boards.find(item => item.key === raw)?.key ?? (route.query.q || route.query.status || route.query.sort ? 'published' : 'overview')
})
const {
  records, loading, error, reload, page, filter, filtered, searchText, statuses, status, role, sorts, sort, needsVerification
} = useTaskRecords(board)
const emptyText = computed(() => {
  if (filtered.value) return '没有符合条件的记录'
  switch (board.value) {
    case 'published': return '还没有发布过任务'
    case 'applications': return '还没有申请过任务'
    case 'accepted': return '还没有接过任务'
    case 'drafts': return '还没有草稿，写不完的需求可以先存起来'
    case 'history': return '还没有协作记录'
    default: return '还没有参与过任务'
  }
})
const searchHint = computed(() => {
  if (board.value === 'applications') return '搜索任务或申请留言'
  return board.value === 'drafts' ? '搜索草稿标题或描述' : '搜索任务标题或描述'
})

function bothCancelled(task: Schema<'TaskView'>['status'], application: Schema<'TaskApplicationView'>['status']) {
  return task === 'CANCELLED' && application === 'CANCELLED'
}

function selectBoard(next: TaskBoard) {
  if (board.value === next) return
  void router.replace({ query: { board: next === 'overview' ? undefined : next } })
}

async function withdraw(applicationId?: number) {
  if (!applicationId) return
  try {
    await ElMessageBox.confirm('确认撤回本次接单申请？', '撤回申请', {
      type: 'warning', confirmButtonText: '撤回申请', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(() => withdrawApplication(applicationId), '申请已撤回')) await reload()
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
  if (await run(() => deleteTaskDraft(id), '草稿已删除')) await reload()
}
</script>

<template>
  <section class="task-workspace" aria-label="我的任务">
    <nav class="task-menu" aria-label="任务栏目">
      <button
        v-for="item in boards"
        :key="item.key"
        type="button"
        :aria-current="board === item.key ? 'page' : undefined"
        @click="selectBoard(item.key)"
      >
        <component :is="item.icon" :size="17" aria-hidden="true" />
        {{ item.label }}
      </button>
    </nav>

    <div class="work-list">
      <header v-if="board !== 'overview'" class="work-head">
        <h1>{{ boards.find(item => item.key === board)?.label }}</h1>
        <form v-if="!needsVerification" class="work-filters" role="search" @submit.prevent="filter('q', searchText)">
          <el-input v-model="searchText" clearable :placeholder="searchHint" :aria-label="searchHint" @clear="filter('q', '')">
            <template #prefix><button type="submit" aria-label="搜索"><Search :size="16" /></button></template>
          </el-input>
          <el-select v-if="board === 'history'" :model-value="role || ''" placeholder="全部角色" aria-label="按角色筛选" @change="filter('role', $event)">
            <el-option label="全部角色" value="" />
            <el-option v-for="(label, value) in fulfillmentRoles" :key="value" :label="label" :value="value" />
          </el-select>
          <el-select v-if="statuses" :model-value="status || ''" placeholder="全部状态" aria-label="按状态筛选" @change="filter('status', $event)">
            <el-option label="全部状态" value="" />
            <el-option v-for="(label, value) in statuses" :key="value" :label="label" :value="value" />
          </el-select>
          <el-select :model-value="sort" aria-label="排序方式" @change="filter('sort', $event)">
            <el-option v-for="(label, value) in sorts" :key="value" :label="label" :value="value" />
          </el-select>
        </form>
      </header>

      <template v-if="board === 'overview'">
        <TaskOverviewSection section="PENDING" />
        <TaskOverviewSection section="ACTIVE" />
        <TaskOverviewSection section="ENDED" />
        <EmptyState class="no-tasks" text="还没有参与过任务">
          <template #action>
            <router-link class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去发现找任务</router-link>
          </template>
        </EmptyState>
      </template>

      <section v-else-if="needsVerification" class="verify-prompt">
        <span>完成校园实名认证后可保存和发布任务草稿。</span>
        <router-link :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }">
          <el-button type="primary" size="small">前往实名认证</el-button>
        </router-link>
      </section>

      <template v-else>
        <LoadState :loading="loading" :error="error" :empty="!records?.result.items?.length" :empty-text="emptyText" @retry="reload">
          <template #empty>
            <router-link v-if="!filtered && board !== 'drafts'" class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去发现找任务</router-link>
          </template>
          <div v-if="records?.kind === 'published'">
            <TaskWorkRow
              v-for="item in records.result.items" :key="item.id"
              :meta="[item.category && taskCategories[item.category], item.campus, '发布于 ' + formatDateTime(item.createdAt)]"
              :item="publishedItem(item)"
            />
          </div>
          <div v-else-if="records?.kind === 'fulfillments'">
            <TaskWorkRow
              v-for="item in records.result.items" :key="item.fulfillment?.id"
              :show-role="board === 'history'"
              :meta="[item.task?.campus, item.task?.location, '接单于 ' + formatDateTime(item.fulfillment?.acceptedAt)]"
              :item="historyItem(item)"
            />
          </div>
          <div v-else-if="records?.kind === 'applications'">
            <TaskListRow
              v-for="{ task, application } in records.result.items" :key="application?.id"
              :to="applicationDestination({ task, application })" :title="task?.title"
              :peer-name="task?.requesterName" :peer-id="task?.requesterId"
              :note="application?.message && '申请留言 ' + application.message"
            >
              <template #icon><ClipboardList :size="18" /></template>
              <span v-if="task?.requesterName">{{ task.requesterName }}</span>
              <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
              <span v-if="task?.status && !bothCancelled(task.status, application?.status)">
                任务{{ taskStatuses[task.status] }}
              </span>
              <span>申请于 {{ formatDateTime(application?.createdAt) }}</span>
              <template #actions>
                <el-button
                  v-if="application?.status === 'PENDING'" class="card-control" link type="danger"
                  :disabled="busy" @click="withdraw(application.id)"
                >撤回申请</el-button>
                <span v-if="application?.status" class="progress">
                  {{ bothCancelled(task?.status, application.status) ? '任务已取消' : applicationStatuses[application.status] }}
                  <ChevronRight :size="15" />
                </span>
              </template>
            </TaskListRow>
          </div>
          <div v-else-if="records?.kind === 'drafts'">
            <TaskListRow
              v-for="draft in records.result.items" :key="draft.id"
              :title="draft.title || '未命名草稿'" :note="draft.description"
              :to="draft.id ? { name: 'task-draft-edit', params: { draftId: draft.id } } : undefined"
            >
              <template #icon><FileEdit :size="18" /></template>
              <span>{{ draft.category ? taskCategories[draft.category] : '未选品类' }}</span>
              <span v-if="draft.campus">{{ draft.campus }}</span>
              <span v-if="draft.updatedAt">编辑于 {{ formatRelativeTime(draft.updatedAt) }}</span>
              <template #actions>
                <span class="progress">继续编辑 <ChevronRight :size="15" /></span>
                <el-button class="card-control" link type="danger" :disabled="busy" @click="removeDraft(draft)">
                  <Trash2 :size="14" />删除
                </el-button>
              </template>
            </TaskListRow>
          </div>
        </LoadState>
        <PagePagination v-if="!error" v-model="page" :total="records?.result.total" :size="records?.result.size" />
      </template>
    </div>
  </section>
</template>

<style scoped>
.task-workspace {
  display: grid;
  grid-template-columns: 204px minmax(0, 1fr);
  flex: 1 0 auto;
  overflow: hidden;
  background: var(--color-surface);
  border-radius: 14px;
  box-shadow: 0 6px 24px rgb(32 46 81 / 7%);
}
.task-menu {
  display: grid;
  align-content: start;
  padding: 16px 12px;
  gap: 3px;
  background: #f8f9fc;
  border-right: 1px solid #e4e6ef;
}
.task-menu button {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 12px 15px;
  background: transparent;
  border: 0;
  color: var(--color-text-secondary);
  border-radius: 7px;
  font: inherit;
  cursor: pointer;
}
.task-menu button:hover { background: var(--color-surface-hover); }
.task-menu button[aria-current] { background: #eee5f4; color: var(--color-brand); font-weight: 650; }
.task-menu button:nth-child(5) { position: relative; margin-top: 22px; }
.task-menu button:nth-child(5)::before { content: ''; position: absolute; inset: -12px 10px auto; height: 1px; background: var(--color-border-soft); }
.work-list { min-width: 0; container-type: inline-size; padding: 24px 28px 12px; }
.work-head, .work-filters, .verify-prompt { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.work-head, .verify-prompt { justify-content: space-between; }
.work-head { margin: -24px -28px 0; min-height: 68px; padding: 14px 28px; border-bottom: 1px solid var(--color-divider); }
.work-head + :deep(.load-error) { margin-top: 16px; }
.no-tasks:not(:only-child) { display: none; }
.work-head h1 { font-size: 1.12rem; margin: 0; }
.work-filters .el-input { width: 212px; }
.work-filters :deep(.el-input__wrapper) { background: #f4f5f9; border-radius: 8px; }
.work-filters :deep(.el-input__wrapper:not(.is-focus)) { box-shadow: none; }
.work-filters button { display: flex; padding: 0; border: 0; color: var(--color-text-secondary); background: transparent; cursor: pointer; }
.work-filters .el-select { width: 132px; }
.work-list :deep(.el-pagination) { overflow-x: auto; padding-bottom: 12px; }
.verify-prompt { padding: 16px; font-size: var(--font-size-sm); }
@media (max-width: 880px) {
  .task-workspace { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto 1fr; }
  .task-menu { grid-template-columns: repeat(6, 1fr); padding: 6px; border-right: 0; border-bottom: 1px solid #e4e6ef; }
  .task-menu button { justify-content: center; padding: 9px 2px; font-size: var(--font-size-sm); }
  .task-menu button:nth-child(5) { margin: 0; }
  .task-menu button:nth-child(5)::before, .task-menu svg { display: none; }
  .work-list { padding: 16px 16px 10px; }
  .work-head { margin: -16px -16px 0; padding: 14px 16px; }
}
@media (max-width: 610px) {
  .task-menu { grid-template-columns: repeat(3, 1fr); }
}
@container (max-width: 725px) {
  .work-filters .el-input { width: 202px; }
  .work-filters .el-select { width: 110px; }
  .work-filters { gap: 8px; }
  .work-filters :deep(.el-select__wrapper) { padding-inline: 8px; gap: 3px; font-size: 13px; }
}
@container (max-width: 620px) {
  .work-filters { width: 100%; }
  .work-filters .el-input { flex: 1.8; min-width: 194px; }
  .work-filters .el-select { flex: 1; min-width: 0; }
}
@container (max-width: 520px) {
  .work-filters .el-input { flex: 0 0 100%; }
}
</style>
