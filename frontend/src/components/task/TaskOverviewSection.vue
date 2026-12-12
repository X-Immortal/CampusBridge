<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight } from '@lucide/vue'
import { getTaskOverview } from '@/api/account'
import type { Query, Result } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useRequest } from '@/composables/useRequest'
import { formatRelativeTime } from '@/composables/presentation'
import { taskActions, taskDestination, taskProgress, taskRoles, taskTimeLimit } from '@/composables/task/taskOverview'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import RecordRow from '@/components/shared/RecordRow.vue'

const props = defineProps<{ section: NonNullable<Query<'taskOverview'>['section']> }>()
const route = useRoute()
const router = useRouter()
const overview = useTaskOverviewStore()
const { data, loading, error, load } = useRequest<Result<'taskOverview'>>()
const pending = computed(() => props.section === 'PENDING')
const pageKey = computed(() => pending.value ? 'pendingPage' : 'recentPage')
const page = computed({
  get: () => Math.max(1, Math.floor(Number(route.query[pageKey.value]) || 1)),
  set: value => { void router.replace({ query: { ...route.query, [pageKey.value]: value > 1 ? value : undefined } }) }
})

async function reload() {
  const current = page.value
  await load(() => getTaskOverview({ section: props.section, page: current, size: 6 }))
  if (loading.value || error.value || current !== page.value) return
  if (!data.value?.items?.length && current > 1) page.value = 1
}

watch([page, () => props.section, () => overview.revision], reload, { immediate: true })
</script>

<template>
  <section v-if="!pending || data?.total || error || !data" class="paper-surface overview-section">
    <header class="mine-head">
      <h2>
        {{ pending ? '需要我处理' : '最近进展' }}
        <span v-if="pending && data?.total" class="overview-count tabular">{{ data.total }}</span>
      </h2>
      <router-link
        v-if="!pending"
        class="action-link"
        :to="{ name: 'my-tasks', query: { board: 'history' } }"
      >全部协作记录 <ArrowRight :size="14" aria-hidden="true" /></router-link>
    </header>
    <LoadState
      :loading="loading && data?.page !== page"
      :error="error"
      :empty="!data?.items?.length"
      empty-text="暂无其他进展"
      @retry="reload"
    >
      <template #empty>
        <router-link class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去发现找任务</router-link>
      </template>
      <div>
        <RecordRow
          v-for="item in data?.items"
          :key="item.taskId"
          :title="item.title"
          :meta="[item.myRole && taskRoles[item.myRole], item.peerName, taskTimeLimit(item) || formatRelativeTime(item.updatedAt)]"
          :to="taskDestination(item.taskId, item.fulfillmentId)"
        >
          <template #status>{{ taskProgress(item) }}</template>
          <template #action>
            <router-link
              v-if="item.nextAction && item.taskId"
              class="action-link card-control"
              :to="taskDestination(item.taskId, item.fulfillmentId)!"
            >
              {{ taskActions[item.nextAction] }} <ArrowRight :size="14" aria-hidden="true" />
            </router-link>
          </template>
        </RecordRow>
      </div>
    </LoadState>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </section>
</template>

<style scoped>
.overview-section {
  padding: 18px 22px 8px;
}
.mine-head {
  align-items: center;
  margin-bottom: 4px;
}
.mine-head h2 {
  margin: 0;
  font-size: 1.06rem;
}
.overview-count {
  color: var(--color-brand);
  margin-left: 4px;
}
</style>
