<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Clock } from '@lucide/vue'
import { publicTasks } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { rewardTypes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const router = useRouter()
const page = ref(1)
const { data, loading, error, load } = useRequest<Result<'publicTasks'>>()
const reload = () => load(() => publicTasks(props.userId, { page: page.value, size: 10 }))
watch([() => props.userId, page], reload, { immediate: true })
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无公开发单记录" @retry="reload">
      <div class="pub-task-list">
        <article v-for="item in data?.items" :key="item.id" class="pub-task-row">
          <div class="pub-task-row__main">
            <div class="actions">
              <DisplayLabel :value="item.category" :labels="taskCategories" :dot="false" />
              <DisplayLabel :value="item.status" :labels="taskStatuses" />
              <DisplayLabel :value="item.rewardType" :labels="rewardTypes" tone="neutral" :dot="false" />
            </div>
            <router-link
              v-if="item.id && router.hasRoute('task-detail')"
              class="link-title pub-task-row__title"
              :to="{ name: 'task-detail', params: { taskId: item.id } }"
            >
              {{ item.title }}
            </router-link>
            <strong v-else class="pub-task-row__title">{{ item.title }}</strong>
          </div>
          <div class="pub-task-row__right tabular">
            <span v-if="item.deadline" class="muted meta-time">
              <Clock :size="12" aria-hidden="true" />
              截止 {{ formatDateTime(item.deadline) }}
            </span>
            <router-link
              v-if="item.id && router.hasRoute('task-detail')"
              class="action-link"
              :to="{ name: 'task-detail', params: { taskId: item.id } }"
            >
              详情
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </article>
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.pub-task-list {
  display: grid;
}

.pub-task-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
  padding: 14px 0;
}

.pub-task-row:first-child {
  padding-top: 4px;
}

.pub-task-row + .pub-task-row {
  border-top: 1px solid var(--color-border-soft);
}

.pub-task-row__main {
  display: grid;
  gap: 6px;
}

.pub-task-row__title {
  font-size: var(--font-size-base);
}

.pub-task-row__right {
  display: inline-flex;
  align-items: center;
  gap: 14px;
}

.meta-time {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
}
</style>
