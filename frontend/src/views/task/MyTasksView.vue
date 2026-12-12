<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowRight, FileEdit, Trash2 } from '@lucide/vue'
import { listMyFulfillments, listMyTasks } from '@/api/account'
import { deleteTaskDraft, listMyApplications, listTaskDrafts, withdrawApplication } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { applicationStatuses, fulfillmentStatuses, taskCategories, taskSorts, taskStatuses } from '@/constants/task'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import RecordRow from '@/components/shared/RecordRow.vue'
import TaskOverviewSection from '@/components/task/TaskOverviewSection.vue'
import { applicationDestination, historyAction, taskRoles } from '@/composables/task/taskOverview'
import TaskReward from '@/components/task/TaskReward.vue'

type Board = 'overview' | 'published' | 'applications' | 'accepted' | 'drafts' | 'history'
type TaskStatus = NonNullable<Query<'listMyTasks'>['status']>
type FulfillmentStatus = NonNullable<Query<'listMyFulfillments'>['status']>
type Sort = NonNullable<Query<'listMyTasks'>['sortBy']>
type Role = NonNullable<Query<'listMyFulfillments'>['role']>

const boards: { key: Board; label: string }[] = [
  { key: 'overview', label: '概览' },
  { key: 'published', label: '我发布的' },
  { key: 'applications', label: '我申请的' },
  { key: 'accepted', label: '我接的' },
  { key: 'drafts', label: '草稿箱' }
]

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
  if (raw === 'history') return raw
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

function taskMeta(category?: Schema<'PublicTaskSummary'>['category'], campus?: string, createdAt?: string) {
  return [category && taskCategories[category], campus, createdAt && '发布于 ' + formatDateTime(createdAt)]
}
</script>

<template>
  <section class="page-detail stack task-workspace">
    <header class="mine-head">
      <h1 class="mine-head__title">我的任务</h1>

      <div v-if="board === 'published'" class="mine-chips" role="group" aria-label="排序方式">
        <button
          v-for="[value, label] in sortEntries"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': sortBy === value }"
          :aria-pressed="sortBy === value"
          @click="selectSort(value)"
        >
          {{ label }}
        </button>
      </div>
    </header>

    <div class="mine-tabs" role="group" aria-label="任务栏目">
      <button
        v-for="item in boards"
        :key="item.key"
        type="button"
        class="mine-tab"
        :class="{ 'is-active': (board === 'history' ? 'overview' : board) === item.key }"
        :aria-pressed="(board === 'history' ? 'overview' : board) === item.key"
        @click="selectBoard(item.key)"
      >
        {{ item.label }}
      </button>
    </div>

    <header v-if="board === 'history'" class="mine-head">
      <h2>全部协作记录</h2>
      <div class="mine-chips" role="group" aria-label="按角色筛选">
        <button type="button" class="filter-chip" :class="{ 'is-active': !role }" @click="selectRole()">全部角色</button>
        <button type="button" class="filter-chip" :class="{ 'is-active': role === 'REQUESTER' }" @click="selectRole('REQUESTER')">发布者</button>
        <button type="button" class="filter-chip" :class="{ 'is-active': role === 'PROVIDER' }" @click="selectRole('PROVIDER')">接单者</button>
      </div>
    </header>

    <form v-if="board === 'published' || board === 'accepted' || board === 'history'" class="task-search" role="search" @submit.prevent="search">
      <el-input v-model="searchText" clearable placeholder="搜索任务标题或描述" aria-label="搜索任务标题或描述" @clear="search" />
      <el-button native-type="submit">搜索</el-button>
    </form>

    <template v-if="board === 'overview'">
      <TaskOverviewSection section="PENDING" />
      <TaskOverviewSection section="RECENT" />
    </template>

    <template v-else-if="board === 'published'">
      <div class="mine-chips" role="group" aria-label="按任务状态筛选">
        <button type="button" class="filter-chip" :class="{ 'is-active': !taskStatus }" @click="selectStatus()">全部状态</button>
        <button
          v-for="item in taskStatusOrder"
          :key="item"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': taskStatus === item }"
          @click="selectStatus(item)"
        >
          {{ taskStatuses[item] }}
        </button>
      </div>

      <LoadState
        :loading="tasks.loading.value"
        :error="tasks.error.value"
        :empty="!tasks.data.value?.items?.length"
        :empty-text="keyword || taskStatus ? '没有符合条件的任务' : '还没有发布过任务'"
        @retry="reloadPublished"
      >
        <div>
          <RecordRow
            v-for="item in tasks.data.value?.items ?? []"
            :key="item.id"
            :title="item.title || '未命名任务'"
            :description="item.description"
            :meta="taskMeta(item.category, item.campus, item.createdAt)"
            :to="item.id ? { name: 'task-detail', params: { taskId: item.id } } : undefined"
          >
            <template #status>
              <DisplayLabel :value="item.status" :labels="taskStatuses" />
            </template>
            <template #amount>
              <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
            </template>
            <template #action>
              <router-link
                v-if="item.currentFulfillmentId"
                class="action-link card-control"
                :to="{ name: 'fulfillment-detail', params: { fulfillmentId: item.currentFulfillmentId } }"
              >
                查看进展 <ArrowRight :size="13" aria-hidden="true" />
              </router-link>
            </template>
          </RecordRow>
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
      <div class="mine-chips" role="group" aria-label="按协作状态筛选">
        <button type="button" class="filter-chip" :class="{ 'is-active': !acceptedStatus }" @click="selectStatus()">全部状态</button>
        <button
          v-for="item in fulfillmentStatusOrder"
          :key="item"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': acceptedStatus === item }"
          @click="selectStatus(item)"
        >
          {{ fulfillmentStatuses[item] }}
        </button>
      </div>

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
          <RecordRow
            v-for="item in fulfillments.data.value?.items"
            :key="item.fulfillment?.id"
            :title="item.task?.title"
            :meta="[
              board === 'history' && item.myRole && taskRoles[item.myRole],
              item.peerName, item.task?.campus, item.task?.location,
              '接单于 ' + formatDateTime(item.fulfillment?.acceptedAt)
            ]"
            :to="item.fulfillment?.id ? { name: 'fulfillment-detail', params: { fulfillmentId: item.fulfillment.id } } : undefined"
          >
            <template #status>
              <DisplayLabel :value="item.fulfillment?.status" :labels="fulfillmentStatuses" />
            </template>
            <template #amount>
              <TaskReward :type="item.task?.rewardType" :amount="item.task?.rewardAmount" :description="item.task?.rewardDescription" />
            </template>
            <template #action>
              <span class="action-link">{{ historyAction(item) }} <ArrowRight :size="13" aria-hidden="true" /></span>
            </template>
          </RecordRow>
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
  </section>
</template>

<style scoped>
.task-workspace {
  max-width: 980px;
  margin-inline: auto;
}

.task-search {
  display: flex;
  gap: 8px;
  max-width: 430px;
}

.mine-head h2 {
  font-size: 1.06rem;
  margin: 0;
}

@media (max-width: 540px) {
  .mine-tabs {
    flex-wrap: nowrap;
    overflow-x: auto;
  }
  .mine-tab {
    padding-inline: 6px;
    white-space: nowrap;
  }
}
.verify-prompt {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}
</style>
