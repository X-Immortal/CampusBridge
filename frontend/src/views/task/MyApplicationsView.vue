<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { ArrowRight, Clock3, MapPin } from '@lucide/vue'
import { listMyApplications, withdrawApplication } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { applicationStatuses, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

type AppStatus = NonNullable<Schema<'TaskApplicationView'>['status']>

const { data, loading, error, load } = useRequest<Schema<'MyTaskApplicationView'>[]>()
const { busy, run } = useAction()
const filterStatus = ref<AppStatus | undefined>(undefined)

const statusEntries = Object.entries(applicationStatuses) as [AppStatus, string][]

const filteredItems = computed(() => {
  const items = data.value ?? []
  if (!filterStatus.value) return items
  return items.filter(item => item.application?.status === filterStatus.value)
})

function reload() {
  return load(listMyApplications)
}

async function withdraw(id?: number) {
  if (!id) return
  try {
    await ElMessageBox.confirm('确认撤回本次接单申请？', '撤回申请', {
      type: 'warning', confirmButtonText: '撤回申请', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(() => withdrawApplication(id), '申请已撤回')) await reload()
}

onMounted(reload)
</script>

<template>
  <WorkspaceTaskNav>
    <header class="ws-head">
      <div class="ws-head__top">
        <div class="ws-head__title">
          <h1 class="section-title">我的申请</h1>
          <span v-if="data" class="ws-count tabular">{{ filteredItems.length }}</span>
        </div>
      </div>

      <div class="ws-chips" role="group" aria-label="按申请状态筛选">
        <button
          type="button"
          class="filter-chip"
          :class="{ 'is-active': !filterStatus }"
          @click="filterStatus = undefined"
        >
          全部状态
        </button>
        <button
          v-for="[value, label] in statusEntries"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': filterStatus === value }"
          @click="filterStatus = filterStatus === value ? undefined : value"
        >
          {{ label }}
        </button>
      </div>
    </header>

    <LoadState
      :loading="loading"
      :error="error"
      :empty="!filteredItems.length"
      :empty-text="filterStatus ? '该状态下没有申请记录' : '你还没有提交过接单申请'"
      @retry="reload"
    >
      <div class="app-grid">
        <article v-for="{ application, task } in filteredItems" :key="application?.id" class="paper-surface app-card">
          <div class="app-card__top">
            <div class="app-card__badges">
              <DisplayLabel :value="application?.status" :labels="applicationStatuses" />
              <DisplayLabel v-if="task?.status" :value="task.status" :labels="taskStatuses" :dot="false" />
            </div>
            <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
          </div>

          <h2 class="app-card__title">
            <router-link v-if="task?.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
              {{ task.title }}
            </router-link>
          </h2>

          <p v-if="application?.message" class="app-card__msg">{{ application.message }}</p>

          <div class="app-card__meta tabular">
            <span v-if="task?.category">{{ taskCategories[task.category] }}</span>
            <span v-if="task?.campus" class="meta-item"><MapPin :size="12" aria-hidden="true" /> {{ task.campus }}</span>
            <span class="meta-item"><Clock3 :size="12" aria-hidden="true" /> 申请于 {{ formatDateTime(application?.createdAt) }}</span>
          </div>

          <footer class="app-card__foot">
            <span v-if="application?.handledAt" class="muted tabular">处理于 {{ formatDateTime(application.handledAt) }}</span>
            <div class="actions app-card__actions">
              <router-link
                v-if="application?.status === 'ACCEPTED' && task?.currentFulfillmentId"
                class="action-link card-control"
                :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
              >
                进入履约 <ArrowRight :size="13" aria-hidden="true" />
              </router-link>
              <el-button
                v-if="application?.status === 'PENDING'"
                class="card-control"
                size="small"
                link
                type="danger"
                :disabled="busy"
                @click="withdraw(application.id)"
              >
                撤回申请
              </el-button>
            </div>
          </footer>
        </article>
      </div>
    </LoadState>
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
  gap: 10px;
}

.ws-head__title {
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
}

.ws-count {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.ws-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.app-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.app-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 18px 14px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.app-card:hover {
  border-color: var(--color-brand-border);
  box-shadow: var(--shadow-card-hover);
}

.app-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.app-card__badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.app-card__title {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: 700;
  line-height: 1.4;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.app-card:hover .app-card__title a {
  color: var(--color-brand);
}

.app-card__msg {
  margin: 0;
  padding: 8px 10px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.55;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.app-card__meta {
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

.app-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 4px;
  font-size: var(--font-size-xs);
}

.app-card__actions {
  margin-left: auto;
}

@media (max-width: 720px) {
  .app-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
