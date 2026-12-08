<script setup lang="ts">
import { onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { Clock, MapPin } from '@lucide/vue'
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
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">我的申请</h1>
        <p class="page-subtitle">跟踪你提交的接单申请状态与对应任务的招募进度</p>
      </div>
    </header>

    <WorkspaceTaskNav />

    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="你还没有提交过接单申请" @retry="reload">
      <div class="app-list">
        <article v-for="{ application, task } in data" :key="application?.id" class="app-card">
          <div class="app-card__top">
            <div class="actions">
              <DisplayLabel :value="task?.category" :labels="taskCategories" :dot="false" />
              <DisplayLabel :value="task?.status" :labels="taskStatuses" />
              <DisplayLabel :value="application?.status" :labels="applicationStatuses" />
            </div>
            <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
          </div>

          <router-link v-if="task?.id" class="link-title app-card__title" :to="{ name: 'task-detail', params: { taskId: task.id } }">
            {{ task.title }}
          </router-link>

          <p v-if="application?.message" class="preserve-lines app-card__msg">{{ application.message }}</p>

          <div class="app-card__foot tabular">
            <div class="app-card__meta">
              <span v-if="task?.campus"><MapPin :size="12" aria-hidden="true" />{{ task.campus }}</span>
              <span v-if="task?.deadline"><Clock :size="12" aria-hidden="true" />截止 {{ formatDateTime(task.deadline) }}</span>
              <span>申请于 {{ formatDateTime(application?.createdAt) }}</span>
              <span v-if="application?.handledAt">处理于 {{ formatDateTime(application.handledAt) }}</span>
            </div>
            <div class="actions">
              <router-link v-if="task?.id" class="action-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
                查看任务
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
          </div>
        </article>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.app-list {
  display: grid;
  gap: 12px;
}

.app-card {
  display: grid;
  gap: 10px;
  padding: 18px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
}

.app-card__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.app-card__title {
  font-size: var(--font-size-lg);
}

.app-card__msg {
  margin: 0;
  padding: 10px 14px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.app-card__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.app-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 14px;
}

.app-card__meta > span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
</style>
