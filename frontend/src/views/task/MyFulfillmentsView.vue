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
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">我的履约</h1>
        <p class="page-subtitle">查看你作为发布者或接单者参与的每一次任务履约与验收记录</p>
      </div>
    </header>

    <div class="workspace-toolbar">
      <WorkspaceTaskNav />
      <div class="actions" role="group" aria-label="按履约角色筛选">
        <button type="button" class="filter-chip" :class="{ 'is-active': !role }" @click="selectRole(undefined)">全部角色</button>
        <button
          v-for="(label, value) in fulfillmentRoles"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': role === value }"
          @click="selectRole(value as Query<'listMyFulfillments'>['role'])"
        >
          我作为{{ label }}
        </button>
      </div>
    </div>

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无履约记录" @retry="reload">
      <div class="fulfillment-list">
        <article v-for="{ fulfillment, task } in data?.items" :key="fulfillment?.id" class="fulfillment-card">
          <div class="fulfillment-card__top">
            <div class="actions">
              <DisplayLabel :value="fulfillment?.status" :labels="fulfillmentStatuses" />
              <DisplayLabel :value="task?.status" :labels="taskStatuses" :dot="false" />
            </div>
            <span class="muted tabular">履约 #{{ fulfillment?.id }}</span>
          </div>

          <router-link
            v-if="fulfillment?.id"
            class="link-title fulfillment-card__title"
            :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }"
          >
            {{ task?.title || `履约 #${fulfillment.id}` }}
          </router-link>

          <div class="fulfillment-card__foot tabular">
            <span class="muted">接单于 {{ formatDateTime(fulfillment?.acceptedAt) }}</span>
            <div class="actions">
              <router-link v-if="task?.id" class="crumb-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
                查看原任务
              </router-link>
              <router-link
                v-if="fulfillment?.id"
                class="action-link"
                :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }"
              >
                进入履约详情
                <ArrowRight :size="14" aria-hidden="true" />
              </router-link>
            </div>
          </div>
        </article>
      </div>
    </LoadState>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </section>
</template>

<style scoped>
.workspace-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.fulfillment-list {
  display: grid;
  gap: 12px;
}

.fulfillment-card {
  display: grid;
  gap: 10px;
  padding: 18px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
}

.fulfillment-card__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.fulfillment-card__title {
  font-size: var(--font-size-lg);
}

.fulfillment-card__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
  font-size: var(--font-size-xs);
}
</style>
