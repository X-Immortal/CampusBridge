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

watch(() => props.userId, () => {
  page.value = 1
  void reload()
}, { immediate: true })
watch(page, reload)
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无公开发单记录" @retry="reload">
      <div class="pub-task-grid">
        <article v-for="item in data?.items" :key="item.id" class="paper-surface pub-task-card">
          <div class="pub-task-card__head">
            <DisplayLabel :value="item.category" :labels="taskCategories" :dot="false" />
            <DisplayLabel :value="item.status" :labels="taskStatuses" />
            <DisplayLabel :value="item.rewardType" :labels="rewardTypes" tone="neutral" :dot="false" />
          </div>

          <h3 class="pub-task-card__title">
            <router-link
              v-if="item.id && router.hasRoute('task-detail')"
              class="card-link"
              :to="{ name: 'task-detail', params: { taskId: item.id } }"
            >
              {{ item.title }}
            </router-link>
            <span v-else>{{ item.title }}</span>
          </h3>

          <footer class="pub-task-card__foot tabular">
            <span v-if="item.deadline" class="muted meta-time">
              <Clock :size="12" aria-hidden="true" />
              截止 {{ formatDateTime(item.deadline) }}
            </span>
            <span class="action-link pub-task-card__enter">
              查看详情
              <ArrowRight :size="13" aria-hidden="true" />
            </span>
          </footer>
        </article>
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.pub-task-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.pub-task-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 15px 17px 13px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.pub-task-card:hover {
  border-color: var(--color-brand-border);
  box-shadow: var(--shadow-card-hover);
}

.pub-task-card__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.pub-task-card__title {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  line-height: 1.45;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.pub-task-card:hover .pub-task-card__title a {
  color: var(--color-brand);
}

.pub-task-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 4px;
  font-size: var(--font-size-xs);
}

.meta-time {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.pub-task-card__enter {
  margin-left: auto;
}

@media (max-width: 680px) {
  .pub-task-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
