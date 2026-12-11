<script setup lang="ts">
import { useSessionStore } from '@/stores/session'
import { computed, watch } from 'vue'
import { ArrowRight } from '@lucide/vue'
import { listMyFulfillments } from '@/api/account'
import type { Query, Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime, formatDeadlineStatus } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentStatuses, taskCategories } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useRoute, useRouter } from 'vue-router'
import { useQueryChoice } from '@/composables/useQueryChoice'
import MyShell from '@/components/account/MyShell.vue'

type FulfillmentRole = Query<'listMyFulfillments'>['role']
type FulfillmentStatus = Query<'listMyFulfillments'>['status']

const role = useQueryChoice<NonNullable<FulfillmentRole>>('role', ['REQUESTER', 'PROVIDER'])
const status = useQueryChoice<NonNullable<FulfillmentStatus>>('status', Object.keys(fulfillmentStatuses) as NonNullable<FulfillmentStatus>[])
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const page = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})
const { data, loading, error, load } = useRequest<Schema<'PagedResultMyFulfillmentView'>>()

const statusFilters: { value: FulfillmentStatus; label: string }[] = [
  { value: undefined, label: '全部状态' },
  { value: 'IN_PROGRESS', label: fulfillmentStatuses.IN_PROGRESS },
  { value: 'PENDING_CONFIRMATION', label: fulfillmentStatuses.PENDING_CONFIRMATION },
  { value: 'DISPUTED', label: fulfillmentStatuses.DISPUTED },
  { value: 'COMPLETED', label: fulfillmentStatuses.COMPLETED },
  { value: 'DISPUTE_COMPLETED', label: fulfillmentStatuses.DISPUTE_COMPLETED },
  { value: 'WITHDRAWN', label: fulfillmentStatuses.WITHDRAWN },
  { value: 'TERMINATED_PROVIDER_BREACH', label: fulfillmentStatuses.TERMINATED_PROVIDER_BREACH },
  { value: 'TERMINATED_REQUESTER_BREACH', label: fulfillmentStatuses.TERMINATED_REQUESTER_BREACH }
]

function reload() {
  return load(() => listMyFulfillments({
    page: page.value,
    role: role.value || undefined,
    status: status.value || undefined
  }))
}

/** 三个入口按「现在要我做什么」组织，其余组合收进状态筛选。 */
const quickViews = [
  { label: '需要我处理', role: undefined, status: undefined, mine: true },
  { label: '我接的单', role: 'PROVIDER', status: undefined },
  { label: '我发的单', role: 'REQUESTER', status: undefined },
  { label: '有争议的', role: undefined, status: 'DISPUTED' }
] as const

const activeQuickView = computed(() => {
  if (status.value === 'DISPUTED') return '有争议的'
  if (role.value === 'PROVIDER') return '我接的单'
  if (role.value === 'REQUESTER') return '我发的单'
  return '需要我处理'
})

function chooseView(view: typeof quickViews[number]) {
  void router.replace({ query: { ...route.query, role: view.role, status: view.status, page: undefined } })
}

function nextAction(item?: Schema<'FulfillmentView'>) {
  if (item?.status === 'IN_PROGRESS') return item.providerId === session.identity?.id ? '去交付' : '查看交付进展'
  if (item?.status === 'PENDING_CONFIRMATION') return item.providerId === session.identity?.id ? '查看验收进展' : '去验收'
  if (item?.status === 'DISPUTED') return '查看争议进展'
  return '查看记录'
}

function actionHref(item?: Schema<'FulfillmentView'>) {
  return item?.id ? { name: 'fulfillment-detail', params: { fulfillmentId: item.id } } : undefined
}

function sideLabel(item?: Schema<'FulfillmentView'>) {
  if (item?.status === 'COMPLETED' || item?.status === 'WITHDRAWN') return formatRelativeTime(item.acceptedAt)
  return item?.providerId === session.identity?.id ? '我接单的' : '我发布的'
}


watch([role, status, page], reload, { immediate: true })
</script>

<template>
  <MyShell>
    <header class="mine-head">
      <h1 class="mine-head__title">进行中的</h1>
      <el-popover trigger="click" placement="bottom-end" width="min(520px, calc(100vw - 32px))">
        <template #reference>
          <button type="button" class="quiet-control">
            按状态筛选<template v-if="status">：{{ fulfillmentStatuses[status] }}</template>
          </button>
        </template>
        <div class="mine-chips">
          <button
            v-for="item in statusFilters"
            :key="item.label"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': status === item.value }"
            @click="status = item.value"
          >
            {{ item.label }}
          </button>
        </div>
      </el-popover>
    </header>

    <div class="mine-tabs" role="group" aria-label="按参与方式查看">
      <button
        v-for="view in quickViews"
        :key="view.label"
        type="button"
        class="mine-tab"
        :class="{ 'is-active': activeQuickView === view.label }"
        :aria-pressed="activeQuickView === view.label"
        @click="chooseView(view)"
      >
        {{ view.label }}
      </button>
    </div>

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前筛选下暂无进行中的任务" @retry="reload">
      <div class="paper-list">
        <article v-for="{ fulfillment, task } in data?.items" :key="fulfillment?.id" class="paper-list__row mine-row">
          <div class="mine-row__main">
            <h2 class="mine-row__title">
              <router-link v-if="task?.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
                {{ task.title || `履约 #${fulfillment?.id}` }}
              </router-link>
              <template v-else>{{ task?.title || `履约 #${fulfillment?.id}` }}</template>
            </h2>

            <p class="mine-row__meta tabular">
              <span v-if="task?.category">{{ taskCategories[task.category] }}</span>
              <span v-if="task?.campus">{{ task.campus }}</span>
              <span v-if="fulfillment?.acceptedAt">接单于 {{ formatDateTime(fulfillment.acceptedAt) }}</span>
              <span v-if="task?.deadline">截止 {{ formatDeadlineStatus(task.deadline).text }}</span>
            </p>
          </div>

          <div class="mine-row__side">
            <DisplayLabel :value="fulfillment?.status" :labels="fulfillmentStatuses" />
            <div class="mine-row__actions">
              <span class="muted">{{ sideLabel(fulfillment) }}</span>
              <router-link
                v-if="actionHref(fulfillment)"
                class="action-link card-control"
                :to="actionHref(fulfillment)!"
              >
                {{ nextAction(fulfillment) }} <ArrowRight :size="13" aria-hidden="true" />
              </router-link>
            </div>
          </div>
        </article>
      </div>
    </LoadState>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </MyShell>
</template>

