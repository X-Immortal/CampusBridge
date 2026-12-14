<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getTaskOverview } from '@/api/account'
import type { Query, Result } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import TaskWorkRow from './TaskWorkRow.vue'

const props = defineProps<{ section: Exclude<Query<'taskOverview'>['section'], 'RECENT' | undefined> }>()
const route = useRoute()
const router = useRouter()
const overview = useTaskOverviewStore()
const { data, loading, error, load } = useRequest<Result<'taskOverview'>>()
const titles = { PENDING: '待我处理', ACTIVE: '正在进行', ENDED: '最近结束' }
const pageKey = computed(() => props.section.toLowerCase() + 'Page')
const page = computed({
  get: () => Math.max(1, Math.floor(Number(route.query[pageKey.value]) || 1)),
  set: value => { void router.replace({ query: { ...route.query, collaboration: undefined, [pageKey.value]: value > 1 ? value : undefined } }) }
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
  <section v-if="data?.total || error || loading" class="overview-section">
    <h2>
      {{ titles[section] }}
      <span v-if="section === 'PENDING' && data?.total" class="tabular">{{ data.total }}</span>
    </h2>
    <LoadState
      :loading="loading && data?.page !== page"
      :error="error"
      @retry="reload"
    >
      <div>
        <TaskWorkRow v-for="item in data?.items" :key="item.taskId" :item="item" />
      </div>
    </LoadState>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </section>
</template>

<style scoped>
.overview-section + .overview-section { border-top: 1px solid var(--color-border-soft); padding-top: 20px; margin-top: 6px; }
h2 { margin: 0 0 7px; font-size: 1.08rem; }
h2 span { color: var(--color-brand); margin-left: 5px; }
</style>
