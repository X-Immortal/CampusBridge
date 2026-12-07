<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { listMyApplications, withdrawApplication } from '@/api/task'
import type { Schema } from '@/api/types'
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
    await ElMessageBox.confirm('确认撤回本次接单申请？', '撤回申请', { type: 'warning' })
  } catch {
    return
  }
  if (await run(() => withdrawApplication(id), '申请已撤回')) await reload()
}

onMounted(reload)
</script>

<template>
  <section class="stack">
    <WorkspaceTaskNav />
    <h1 class="section-title">我的申请</h1>
    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="暂无申请" @retry="reload">
      <el-card v-for="{ application, task } in data" :key="application?.id">
        <div class="stack">
          <div class="actions">
            <router-link v-if="task?.id" :to="{ name: 'task-detail', params: { taskId: task.id } }">
              <strong>{{ task.title }}</strong>
            </router-link>
            <DisplayLabel :value="task?.category" :labels="taskCategories" />
            <DisplayLabel :value="task?.status" :labels="taskStatuses" />
            <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
          </div>
          <div v-if="task" class="muted">{{ task.campus }} · {{ formatDateTime(task.deadline) }} 截止</div>
          <div class="preserve-lines">{{ application?.message }}</div>
          <div class="actions">
            <DisplayLabel :value="application?.status" :labels="applicationStatuses" />
            <small class="muted">申请于 {{ formatDateTime(application?.createdAt) }}</small>
            <small v-if="application?.handledAt" class="muted">处理于 {{ formatDateTime(application.handledAt) }}</small>
            <el-button
              v-if="application?.status === 'PENDING'"
              link type="danger" :disabled="busy" @click="withdraw(application.id)"
            >撤回申请</el-button>
          </div>
        </div>
      </el-card>
    </LoadState>
  </section>
</template>
