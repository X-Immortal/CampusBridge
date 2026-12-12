<script setup lang="ts">
import { computed, watch } from 'vue'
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
import MyShell from '@/components/account/MyShell.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import RecordRow from '@/components/shared/RecordRow.vue'
import TaskReward from '@/components/task/TaskReward.vue'

type Board = 'published' | 'accepted' | 'drafts'
type TaskStatus = NonNullable<Query<'listMyTasks'>['status']>
type FulfillmentStatus = NonNullable<Query<'listMyFulfillments'>['status']>
type Sort = NonNullable<Query<'listMyTasks'>['sortBy']>
type Applying = 'APPLYING'

/**
 * 任务只有两种身份：我发出去等别人做，和我接过来要我做。
 * 草稿是还没发出去的第三种状态，独立成 tab。申请中的记录归到「我接单的」里，
 * 因为那正是「我打算做、还在等对方选人」。
 */
const boards: { key: Board; label: string }[] = [
  { key: 'published', label: '我发布的' },
  { key: 'accepted', label: '我接单的' },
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
  return raw === 'accepted' || raw === 'drafts' ? raw : 'published'
})
const status = computed<string | undefined>(() => typeof route.query.status === 'string' ? route.query.status : undefined)
const taskStatus = computed<TaskStatus | undefined>(() =>
  status.value && taskStatusOrder.includes(status.value as TaskStatus) ? status.value as TaskStatus : undefined)
const acceptedStatus = computed<FulfillmentStatus | Applying | undefined>(() => {
  if (status.value === 'APPLYING') return 'APPLYING'
  return status.value && fulfillmentStatusOrder.includes(status.value as FulfillmentStatus)
    ? status.value as FulfillmentStatus
    : undefined
})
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

const pendingApplications = computed(() =>
  (applications.data.value ?? []).filter(item => item.application?.status === 'PENDING'))
const waitingCount = computed(() => pendingApplications.value.length)

function selectBoard(next: Board) {
  if (board.value === next) return
  void router.replace({ query: { ...route.query, board: next === 'published' ? undefined : next, status: undefined, page: undefined } })
}

function selectStatus(next?: string) {
  void router.replace({ query: { ...route.query, status: next, page: undefined } })
}

function selectSort(next: Sort) {
  void router.replace({ query: { ...route.query, sort: next === 'CREATED_AT_DESC' ? undefined : next, page: undefined } })
}

const reloadPublished = () => tasks.load(() => listMyTasks({
  role: 'REQUESTER',
  status: taskStatus.value,
  sortBy: sortBy.value,
  page: page.value,
  size: 12
}))

const reloadAccepted = () => fulfillments.load(() => listMyFulfillments({
  role: 'PROVIDER',
  status: acceptedStatus.value === 'APPLYING' ? undefined : acceptedStatus.value,
  page: page.value,
  size: 12
}))

const reloadApplications = () => applications.load(listMyApplications)

async function reloadDrafts() {
  if (!session.identity?.verified) return
  await Promise.all([drafts.load(listTaskDrafts), reloadApplications()])
}

function reload() {
  if (board.value === 'published') return reloadPublished()
  if (board.value === 'accepted') return Promise.all([reloadAccepted(), reloadApplications()]).then(() => undefined)
  return reloadDrafts()
}

watch([board, status, sortBy, page], reload, { immediate: true })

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

function taskMeta(category?: string, campus?: string, createdAt?: string) {
  return [
    category ? taskCategories[category as keyof typeof taskCategories] : undefined,
    campus,
    createdAt ? `发布于 ${formatDateTime(createdAt)}` : undefined
  ]
}

function nextAction(item?: Schema<'FulfillmentView'>) {
  if (item?.status === 'IN_PROGRESS') return '去交付'
  if (item?.status === 'PENDING_CONFIRMATION') return '查看验收'
  if (item?.status === 'DISPUTED') return '查看争议'
  return '查看记录'
}
</script>

<template>
  <MyShell>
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

    <div class="mine-tabs" role="tablist" aria-label="任务身份">
      <button
        v-for="item in boards"
        :key="item.key"
        type="button"
        role="tab"
        class="mine-tab"
        :class="{ 'is-active': board === item.key }"
        :aria-selected="board === item.key"
        @click="selectBoard(item.key)"
      >
        {{ item.label }}
      </button>
    </div>

    <!-- 我发布的：我在等别人接单或回应 -->
    <template v-if="board === 'published'">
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
        empty-text="还没有发布过任务"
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

    <!-- 我接单的：别人请我做、要我去交付或等对方回应的 -->
    <template v-else-if="board === 'accepted'">
      <div class="mine-chips" role="group" aria-label="按接单状态筛选">
        <button type="button" class="filter-chip" :class="{ 'is-active': !acceptedStatus }" @click="selectStatus()">全部记录</button>
        <button
          type="button"
          class="filter-chip"
          :class="{ 'is-active': acceptedStatus === 'APPLYING' }"
          @click="selectStatus('APPLYING')"
        >
          等待选人{{ waitingCount ? `（${waitingCount}）` : '' }}
        </button>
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
        v-if="acceptedStatus === 'APPLYING'"
        :loading="applications.loading.value"
        :error="applications.error.value"
        :empty="!pendingApplications.length"
        empty-text="没有等待选人的申请"
        @retry="reloadApplications"
      >
        <div>
          <RecordRow
            v-for="{ application, task } in pendingApplications"
            :key="application?.id"
            :title="task?.title || '任务'"
            :description="application?.message || '已提交接单申请，等待发布者选人'"
            :meta="taskMeta(task?.category, task?.campus, application?.createdAt)"
            :to="task?.id ? { name: 'task-detail', params: { taskId: task.id } } : undefined"
          >
            <template #status>
              <DisplayLabel :value="application?.status" :labels="applicationStatuses" />
            </template>
            <template #amount>
              <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
            </template>
            <template #action>
              <el-button size="small" link type="danger" :disabled="busy" @click="withdraw(application?.id)">
                撤回申请
              </el-button>
            </template>
          </RecordRow>
        </div>
      </LoadState>

      <template v-else>
        <LoadState
          :loading="fulfillments.loading.value"
          :error="fulfillments.error.value"
          :empty="!fulfillments.data.value?.items?.length"
          empty-text="当前状态下没有接单记录"
          @retry="reloadAccepted"
        >
          <div>
            <RecordRow
              v-for="{ fulfillment, task } in fulfillments.data.value?.items ?? []"
              :key="fulfillment?.id"
              :title="task?.title || `履约 #${fulfillment?.id}`"
              :meta="taskMeta(task?.category, task?.campus, fulfillment?.acceptedAt)"
              :to="task?.id ? { name: 'task-detail', params: { taskId: task.id } } : undefined"
            >
              <template #status>
                <DisplayLabel :value="fulfillment?.status" :labels="fulfillmentStatuses" />
              </template>
              <template #amount>
                <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
              </template>
              <template #action>
                <router-link
                  v-if="fulfillment?.id"
                  class="action-link card-control"
                  :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }"
                >
                  {{ nextAction(fulfillment) }} <ArrowRight :size="13" aria-hidden="true" />
                </router-link>
              </template>
            </RecordRow>
          </div>
        </LoadState>

        <PagePagination v-model="page" :total="fulfillments.data.value?.total" :size="fulfillments.data.value?.size" />
      </template>
    </template>

    <!-- 草稿箱：还没发出去的 -->
    <template v-else>
      <section v-if="!session.identity?.verified" class="paper-surface verify-prompt">
        <span>完成校园实名认证后可保存和发布任务草稿。</span>
        <router-link :to="{ name: 'account', query: { section: 'verification' } }">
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
  </MyShell>
</template>

<style scoped>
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
