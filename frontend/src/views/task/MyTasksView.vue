<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowRight, ClipboardList, Files, FileEdit, History, PanelsTopLeft, Search, Send, Trash2 } from '@lucide/vue'
import { listMyFulfillments, listMyTasks } from '@/api/account'
import { deleteTaskDraft, listMyApplications, listTaskDrafts, withdrawApplication } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { applicationStatuses, fulfillmentStatuses, taskCategories, taskSorts, taskStatuses } from '@/constants/task'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import EmptyState from '@/components/shared/EmptyState.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import RecordRow from '@/components/shared/RecordRow.vue'
import TaskWorkRow from '@/components/task/TaskWorkRow.vue'
import TaskOverviewSection from '@/components/task/TaskOverviewSection.vue'
import { applicationDestination, historyItem, publishedItem } from '@/composables/task/taskOverview'
import TaskReward from '@/components/task/TaskReward.vue'

type Board = 'overview' | 'published' | 'applications' | 'accepted' | 'drafts' | 'history'
type TaskStatus = NonNullable<Query<'listMyTasks'>['status']>
type FulfillmentStatus = NonNullable<Query<'listMyFulfillments'>['status']>
type Sort = NonNullable<Query<'listMyTasks'>['sortBy']>
type Role = NonNullable<Query<'listMyFulfillments'>['role']>

const boards = [
  { key: 'overview', icon: PanelsTopLeft, label: '概览' },
  { key: 'published', icon: Send, label: '我发布的' },
  { key: 'applications', icon: Files, label: '我申请的' },
  { key: 'accepted', icon: ClipboardList, label: '我接的' },
  { key: 'drafts', icon: FileEdit, label: '草稿箱' },
  { key: 'history', icon: History, label: '协作记录' }
] as const

const taskStatusOrder: TaskStatus[] = ['PENDING_REVIEW', 'OPEN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'TERMINATED', 'REJECTED']
const fulfillmentStatusOrder: FulfillmentStatus[] = [
  'IN_PROGRESS', 'PENDING_CONFIRMATION', 'DISPUTED', 'COMPLETED',
  'DISPUTE_COMPLETED', 'WITHDRAWN', 'TERMINATED_PROVIDER_BREACH', 'TERMINATED_REQUESTER_BREACH'
]
const sortEntries = Object.entries(taskSorts) as [Sort, string][]

const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const board = computed<Board>(() => {
  const raw = route.query.board
  if (raw === 'accepted' && route.query.status === 'APPLYING') return 'applications'
  return boards.find(item => item.key === raw)?.key ?? (route.query.q || route.query.status || route.query.sort ? 'published' : 'overview')
})
const status = computed(() => route.query.status)
const taskStatus = computed(() => taskStatusOrder.find(value => value === status.value))
const acceptedStatus = computed(() => fulfillmentStatusOrder.find(value => value === status.value))
const role = computed<Role | undefined>(() => {
  if (board.value === 'accepted') return 'PROVIDER'
  const value = route.query.role
  return value === 'REQUESTER' || value === 'PROVIDER' ? value : undefined
})
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q.trim() || undefined : undefined)
const searchText = ref('')
watch([keyword, board], () => { searchText.value = keyword.value ?? '' }, { immediate: true })
function search() {
  void router.replace({ query: { ...route.query, board: board.value, q: searchText.value.trim() || undefined, page: undefined } })
}

const sortBy = computed<Sort>(() =>
  route.query.sort === 'DEADLINE_ASC' || route.query.sort === 'DEADLINE_DESC' ? route.query.sort : 'CREATED_AT_DESC')
const page = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})

const tasks = useRequest<Schema<'PagedResultTaskListItemView'>>()
const fulfillments = useRequest<Schema<'PagedResultMyFulfillmentView'>>()
const applications = useRequest<Schema<'MyTaskApplicationView'>[]>()
const drafts = useRequest<Schema<'TaskDraftView'>[]>()
const { busy, run } = useAction()

function selectBoard(next: Board) {
  if (board.value === next) return
  void router.replace({ query: { board: next === 'overview' ? undefined : next } })
}

function selectRole(next?: Role) {
  void router.replace({ query: { ...route.query, role: next, page: undefined } })
}

function selectStatus(next?: string) {
  void router.replace({ query: { ...route.query, status: next, page: undefined } })
}

function selectSort(next: Sort) {
  void router.replace({ query: { ...route.query, sort: next === 'CREATED_AT_DESC' ? undefined : next, page: undefined } })
}

const reloadPublished = () => tasks.load(() => listMyTasks({
  role: 'REQUESTER',
  keyword: keyword.value,
  status: taskStatus.value,
  sortBy: sortBy.value,
  page: page.value,
  size: 12
}))

const reloadAccepted = () => fulfillments.load(() => listMyFulfillments({
  role: role.value,
  keyword: keyword.value,
  status: acceptedStatus.value,
  page: page.value,
  size: 12
}))

const reloadApplications = () => applications.load(listMyApplications)

async function reloadDrafts() {
  if (!session.identity?.verified) return
  await drafts.load(listTaskDrafts)
}

function reload() {
  if (board.value === 'published') return reloadPublished()
  if (board.value === 'accepted' || board.value === 'history') return reloadAccepted()
  if (board.value === 'applications') return reloadApplications()
  if (board.value === 'drafts') return reloadDrafts()
}

watch([board, status, sortBy, page, role, keyword], reload, { immediate: true })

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
  if (await run(() => deleteTaskDraft(id), '草稿已删除')) await reloadDrafts()
}

const filterable = computed(() => ['published', 'accepted', 'history'].includes(board.value))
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
        <form v-if="filterable" class="work-filters" role="search" @submit.prevent="search">
          <el-input v-model="searchText" clearable placeholder="搜索任务标题或描述" aria-label="搜索任务标题或描述" @clear="search">
            <template #prefix><button type="submit" aria-label="搜索"><Search :size="16" /></button></template>
          </el-input>
          <el-select v-if="board === 'history'" :model-value="role || ''" placeholder="全部角色" aria-label="按角色筛选" @change="selectRole($event || undefined)">
            <el-option label="全部角色" value="" />
            <el-option label="发布者" value="REQUESTER" />
            <el-option label="接单者" value="PROVIDER" />
          </el-select>
          <el-select v-if="board === 'published'" :model-value="taskStatus || ''" placeholder="全部状态" aria-label="按任务状态筛选" @change="selectStatus($event || undefined)">
            <el-option label="全部状态" value="" />
            <el-option v-for="item in taskStatusOrder" :key="item" :value="item" :label="taskStatuses[item]" />
          </el-select>
          <el-select v-else :model-value="acceptedStatus || ''" placeholder="全部状态" aria-label="按协作状态筛选" @change="selectStatus($event || undefined)">
            <el-option label="全部状态" value="" />
            <el-option v-for="item in fulfillmentStatusOrder" :key="item" :value="item" :label="fulfillmentStatuses[item]" />
          </el-select>
          <el-select v-if="board === 'published'" :model-value="sortBy" aria-label="排序方式" @change="selectSort">
            <el-option v-for="[value, label] in sortEntries" :key="value" :value="value" :label="label" />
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

      <template v-else-if="board === 'published'">
        <LoadState
          :loading="tasks.loading.value"
          :error="tasks.error.value"
          :empty="!tasks.data.value?.items?.length"
          :empty-text="keyword || taskStatus ? '没有符合条件的任务' : '还没有发布过任务'"
          @retry="reloadPublished"
        >
          <div>
            <TaskWorkRow
              v-for="item in tasks.data.value?.items"
              :key="item.id"
              :meta="[item.category && taskCategories[item.category], item.campus, '发布于 ' + formatDateTime(item.createdAt)]"
              :item="publishedItem(item)"
            />
          </div>
        </LoadState>

        <PagePagination v-model="page" :total="tasks.data.value?.total" :size="tasks.data.value?.size" />
      </template>

      <template v-else-if="board === 'applications'">
        <LoadState
          :loading="applications.loading.value"
          :error="applications.error.value"
          :empty="!applications.data.value?.length"
          empty-text="还没有申请过任务"
          @retry="reloadApplications"
        >
          <template #empty>
            <router-link class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去发现找任务</router-link>
          </template>
          <div>
            <RecordRow
              v-for="item in applications.data.value"
              :key="item.application?.id"
              :title="item.task?.title"
              :description="item.application?.message"
              :meta="[
                item.task?.requesterName,
                item.task?.status && '任务' + taskStatuses[item.task.status],
                '申请于 ' + formatDateTime(item.application?.createdAt)
              ]"
              :to="applicationDestination(item)"
            >
              <template #status>
                <DisplayLabel :value="item.application?.status" :labels="applicationStatuses" />
              </template>
              <template #amount>
                <TaskReward :type="item.task?.rewardType" :amount="item.task?.rewardAmount" :description="item.task?.rewardDescription" />
              </template>
              <template #action>
                <el-button
                  v-if="item.application?.status === 'PENDING'"
                  class="card-control"
                  size="small"
                  link
                  type="danger"
                  :disabled="busy"
                  @click="withdraw(item.application.id)"
                >撤回申请</el-button>
                <span v-else-if="applicationDestination(item)?.name === 'fulfillment-detail'" class="action-link">查看协作 <ArrowRight :size="13" /></span>
              </template>
            </RecordRow>
          </div>
        </LoadState>
      </template>

      <template v-else-if="board === 'accepted' || board === 'history'">
        <LoadState
          :loading="fulfillments.loading.value"
          :error="fulfillments.error.value"
          :empty="!fulfillments.data.value?.items?.length"
          empty-text="没有符合条件的协作记录"
          @retry="reloadAccepted"
        >
          <template #empty>
            <router-link class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去发现找任务</router-link>
          </template>
          <div>
            <TaskWorkRow
              v-for="item in fulfillments.data.value?.items"
              :key="item.fulfillment?.id"
              :show-role="board === 'history'"
              :meta="[item.task?.campus, item.task?.location, '接单于 ' + formatDateTime(item.fulfillment?.acceptedAt)]"
              :item="historyItem(item)"
            />
          </div>
        </LoadState>

        <PagePagination v-model="page" :total="fulfillments.data.value?.total" :size="fulfillments.data.value?.size" />
      </template>

      <!-- 草稿箱：还没发出去的 -->
      <template v-else>
        <section v-if="!session.identity?.verified" class="paper-surface verify-prompt">
          <span>完成校园实名认证后可保存和发布任务草稿。</span>
          <router-link :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }">
            <el-button type="primary" size="small">前往实名认证</el-button>
          </router-link>
        </section>

        <LoadState
          v-else
          :loading="drafts.loading.value"
          :error="drafts.error.value"
          :empty="!drafts.data.value?.length"
          empty-text="还没有草稿，写不完的需求可以先存起来"
          @retry="reloadDrafts"
        >
          <div>
            <RecordRow
              v-for="draft in drafts.data.value ?? []"
              :key="draft.id"
              :title="draft.title || '未命名草稿'"
              :description="draft.description"
              :meta="[
                draft.category ? taskCategories[draft.category] : '未选品类',
                draft.campus,
                draft.updatedAt ? `更新于 ${formatRelativeTime(draft.updatedAt)}` : undefined
              ]"
              :to="draft.id ? { name: 'task-draft-edit', params: { draftId: draft.id } } : undefined"
            >
              <template #action>
                <router-link
                  v-if="draft.id"
                  :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }"
                  class="action-link card-control"
                >
                  <FileEdit :size="13" aria-hidden="true" /> 继续编辑
                </router-link>
                <el-button size="small" link type="danger" :disabled="busy" @click="removeDraft(draft)">
                  <Trash2 :size="13" style="margin-right: 3px" aria-hidden="true" />删除
                </el-button>
              </template>
            </RecordRow>
          </div>
        </LoadState>
      </template>
    </div>
  </section>
</template>

<style scoped>
.task-workspace { display: grid; grid-template-columns: 194px minmax(0, 1fr); align-items: start; gap: 18px; }
.task-menu, .work-list {
  background: var(--color-surface);
  border-radius: 14px;
  box-shadow: 0 3px 16px rgb(32 46 81 / 4%);
}
.task-menu { display: grid; padding: 12px; gap: 3px; }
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
.task-menu button[aria-current] { background: var(--color-brand-soft); color: var(--color-brand); font-weight: 650; }
.task-menu button:nth-child(5) { position: relative; margin-top: 22px; }
.task-menu button:nth-child(5)::before { content: ''; position: absolute; inset: -12px 10px auto; height: 1px; background: var(--color-border-soft); }
.work-list { min-width: 0; padding: 24px 28px 12px; }
.work-head, .work-filters, .verify-prompt { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.work-head, .verify-prompt { justify-content: space-between; margin-bottom: 12px; }
.no-tasks:not(:only-child) { display: none; }
.work-head h1 { font-size: 1.12rem; margin: 0; }
.work-filters .el-input { width: 225px; }
.work-filters button { display: flex; padding: 0; border: 0; color: var(--color-text-secondary); background: transparent; cursor: pointer; }
.work-filters .el-select { width: 144px; }
.work-list :deep(.el-pagination) { overflow-x: auto; padding-bottom: 12px; }
.verify-prompt { padding: 16px; font-size: var(--font-size-sm); }
@media (max-width: 880px) {
  .task-workspace { grid-template-columns: minmax(0, 1fr); gap: 10px; }
  .task-menu { grid-template-columns: repeat(6, 1fr); padding: 6px; }
  .task-menu button { justify-content: center; padding: 9px 2px; font-size: var(--font-size-sm); }
  .task-menu button:nth-child(5) { margin: 0; }
  .task-menu button:nth-child(5)::before, .task-menu svg { display: none; }
  .work-list { padding: 16px 16px 10px; }
}
@media (max-width: 610px) {
  .task-menu { grid-template-columns: repeat(3, 1fr); }
  .work-filters, .work-filters .el-input { width: 100%; }
  .work-filters .el-select { flex: 1; min-width: 0; }
}
</style>
