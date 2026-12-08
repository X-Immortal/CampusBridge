<script setup lang="ts">
import { onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { ArrowRight } from '@lucide/vue'
import { listMyApplications, withdrawApplication } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { applicationStatuses, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

const { data, loading, error, load } = useRequest<Schema<'MyTaskApplicationView'>[]>()
const { busy, run } = useAction()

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
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <h1 class="section-title">工作台</h1>
      <WorkspaceTaskNav />
    </div>

    <section class="paper-list">
      <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="你还没有提交过接单申请" @retry="reload">
        <article v-for="{ application, task } in data" :key="application?.id" class="paper-list__row app-row">
          <div class="app-row__main">
            <div class="app-row__headline">
              <router-link v-if="task?.id" class="link-title app-row__title" :to="{ name: 'task-detail', params: { taskId: task.id } }">
                {{ task.title }}
              </router-link>
              <DisplayLabel :value="application?.status" :labels="applicationStatuses" />
              <DisplayLabel v-if="task?.status" :value="task.status" :labels="taskStatuses" />
            </div>

            <p v-if="application?.message" class="app-row__msg">{{ application.message }}</p>

            <div class="app-row__meta tabular">
              <span v-if="task?.category">{{ taskCategories[task.category] }}</span>
              <span v-if="task?.campus" class="meta-sep">·</span>
              <span v-if="task?.campus">{{ task.campus }}</span>
              <span class="meta-sep">·</span>
              <span>申请于 {{ formatDateTime(application?.createdAt) }}</span>
              <template v-if="application?.handledAt">
                <span class="meta-sep">·</span>
                <span>处理于 {{ formatDateTime(application.handledAt) }}</span>
              </template>
            </div>
          </div>

          <div class="app-row__side">
            <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
            <router-link
              v-if="application?.status === 'ACCEPTED' && task?.currentFulfillmentId"
              class="action-link"
              :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
            >
              进入履约 <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
            <el-button
              v-if="application?.status === 'PENDING'"
              size="small"
              link
              type="danger"
              :disabled="busy"
              @click="withdraw(application.id)"
            >
              撤回申请
            </el-button>
          </div>
        </article>
      </LoadState>
    </section>
  </section>
</template>

<style scoped>
.app-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px 24px;
}

.app-row__main {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.app-row__headline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.app-row__title {
  font-size: var(--font-size-base);
}

.app-row__msg {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.55;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.app-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-sep {
  opacity: 0.55;
}

.app-row__side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

@media (max-width: 680px) {
  .app-row {
    grid-template-columns: 1fr;
  }

  .app-row__side {
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
  }
}
</style>
