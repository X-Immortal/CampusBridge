<script setup lang="ts">
import { ref, watch } from 'vue'
import { ArrowRight } from '@lucide/vue'
import { listMyFulfillments } from '@/api/account'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentRoles, fulfillmentStatuses, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

const role = ref<Query<'listMyFulfillments'>['role']>()
const page = ref(1)
const { data, loading, error, load } = useRequest<Schema<'PagedResultMyFulfillmentView'>>()

function reload() {
  return load(() => listMyFulfillments({ page: page.value, role: role.value || undefined }))
}

function selectRole(next?: Query<'listMyFulfillments'>['role']) {
  if (role.value === next) return
  role.value = next
  page.value = 1
}

watch([role, page], reload, { immediate: true })
</script>

<template>
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <h1 class="section-title">工作台</h1>
      <WorkspaceTaskNav />
    </div>

    <section class="paper-list">
      <header class="paper-list__head">
        <div class="tab-strip" role="group" aria-label="按履约角色筛选">
          <button type="button" class="tab-strip__btn" :class="{ 'is-active': !role }" @click="selectRole(undefined)">全部</button>
          <button
            v-for="(label, value) in fulfillmentRoles"
            :key="value"
            type="button"
            class="tab-strip__btn"
            :class="{ 'is-active': role === value }"
            @click="selectRole(value as Query<'listMyFulfillments'>['role'])"
          >
            作为{{ label }}
          </button>
        </div>
        <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 条</span>
      </header>
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无履约记录" @retry="reload">
        <article v-for="{ fulfillment, task } in data?.items" :key="fulfillment?.id" class="paper-list__row fulfill-row">
          <div class="fulfill-row__main">
            <div class="fulfill-row__headline">
              <router-link
                v-if="fulfillment?.id"
                class="link-title fulfill-row__title"
                :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }"
              >
                {{ task?.title || `履约 #${fulfillment.id}` }}
              </router-link>
              <DisplayLabel :value="fulfillment?.status" :labels="fulfillmentStatuses" />
              <DisplayLabel v-if="task?.status" :value="task.status" :labels="taskStatuses" :dot="false" />
            </div>
            <div class="fulfill-row__meta tabular">
              <span class="mono">#{{ fulfillment?.id }}</span>
              <span class="meta-sep">·</span>
              <span>接单于 {{ formatDateTime(fulfillment?.acceptedAt) }}</span>
            </div>
          </div>

          <div class="actions">
            <router-link v-if="task?.id" class="crumb-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
              原任务
            </router-link>
            <router-link
              v-if="fulfillment?.id"
              class="action-link"
              :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }"
            >
              履约详情
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </article>
      </LoadState>
    </section>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </section>
</template>

<style scoped>
.fulfill-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 20px;
}

.fulfill-row__main {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.fulfill-row__headline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.fulfill-row__title {
  font-size: var(--font-size-base);
}

.fulfill-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-sep {
  opacity: 0.55;
}
</style>
