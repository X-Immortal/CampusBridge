<script setup lang="ts">
import { computed, watch } from 'vue'
import { ArrowRight, Clock3, ExternalLink } from '@lucide/vue'
import { listMyFulfillments } from '@/api/account'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentRoles, fulfillmentStatuses, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useRoute, useRouter } from 'vue-router'
import { useQueryChoice } from '@/composables/useQueryChoice'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

type FulfillmentRole = Query<'listMyFulfillments'>['role']
type FulfillmentStatus = Query<'listMyFulfillments'>['status']

const role = useQueryChoice<NonNullable<FulfillmentRole>>('role', ['REQUESTER', 'PROVIDER'])
const status = useQueryChoice<NonNullable<FulfillmentStatus>>('status', Object.keys(fulfillmentStatuses) as NonNullable<FulfillmentStatus>[])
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
  { value: 'WITHDRAWN', label: fulfillmentStatuses.WITHDRAWN }
]

function reload() {
  return load(() => listMyFulfillments({
    page: page.value,
    role: role.value || undefined,
    status: status.value || undefined
  }))
}

function selectRole(next?: FulfillmentRole) {
  void router.replace({ query: { ...route.query, role: next, page: undefined } })
}

function selectStatus(next?: FulfillmentStatus) {
  void router.replace({ query: { ...route.query, status: next, page: undefined } })
}

watch([role, status, page], reload, { immediate: true })
</script>

<template>
  <WorkspaceTaskNav>
    <header class="ws-head">
      <h1 class="sr-only">履约进度</h1>
      <div class="ws-head__top">
        <div class="segment-group" role="group" aria-label="按履约角色筛选">
          <button type="button" class="segment-btn" :class="{ 'is-active': !role }" @click="selectRole(undefined)">全部</button>
          <button
            v-for="(label, value) in fulfillmentRoles"
            :key="value"
            type="button"
            class="segment-btn"
            :class="{ 'is-active': role === value }"
            @click="selectRole(value as FulfillmentRole)"
          >
            作为{{ label }}
          </button>
        </div>
      </div>

      <div class="ws-chips" role="group" aria-label="按履约状态筛选">
        <button
          v-for="item in statusFilters"
          :key="item.label"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': status === item.value }"
          @click="selectStatus(item.value)"
        >
          {{ item.label }}
        </button>
      </div>
    </header>

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前筛选下暂无履约记录" @retry="reload">
      <div class="fulfill-grid">
        <article v-for="{ fulfillment, task } in data?.items" :key="fulfillment?.id" class="paper-surface fulfill-card">
          <div class="fulfill-card__head">
            <div class="fulfill-card__badges">
              <DisplayLabel :value="fulfillment?.status" :labels="fulfillmentStatuses" />
              <DisplayLabel v-if="task?.status" :value="task.status" :labels="taskStatuses" :dot="false" />
            </div>
            <span class="mono muted fulfill-card__id">#{{ fulfillment?.id }}</span>
          </div>

          <h2 class="fulfill-card__title">
            <router-link
              v-if="fulfillment?.id"
              class="card-link"
              :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }"
            >
              {{ task?.title || `履约 #${fulfillment.id}` }}
            </router-link>
          </h2>

          <div class="fulfill-card__meta tabular">
            <span v-if="task?.category">{{ taskCategories[task.category] }}</span>
            <span class="meta-item">
              <Clock3 :size="13" aria-hidden="true" />
              接单于 {{ formatDateTime(fulfillment?.acceptedAt) }}
            </span>
          </div>

          <footer class="fulfill-card__foot">
            <router-link
              v-if="task?.id"
              class="crumb-link card-control"
              :to="{ name: 'task-detail', params: { taskId: task.id } }"
            >
              原任务 <ExternalLink :size="12" aria-hidden="true" />
            </router-link>
            <span class="action-link fulfill-card__enter">
              进入履约 <ArrowRight :size="13" aria-hidden="true" />
            </span>
          </footer>
        </article>
      </div>
    </LoadState>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </WorkspaceTaskNav>
</template>

<style scoped>
.ws-head {
  display: grid;
  gap: 10px;
}

.ws-head__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.ws-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.fulfill-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.fulfill-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 18px 14px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.fulfill-card:hover {
  border-color: var(--color-brand-border);
  box-shadow: var(--shadow-card-hover);
}

.fulfill-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.fulfill-card__badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.fulfill-card__id {
  font-size: var(--font-size-xs);
}

.fulfill-card__title {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: 700;
  line-height: 1.4;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.fulfill-card:hover .fulfill-card__title a {
  color: var(--color-brand);
}

.fulfill-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 12px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.fulfill-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: auto;
  padding-top: 6px;
  font-size: var(--font-size-xs);
}

.fulfill-card__foot .crumb-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.fulfill-card__enter {
  margin-left: auto;
}

@media (max-width: 720px) {
  .fulfill-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
