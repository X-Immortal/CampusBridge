<script setup lang="ts">
import { useSessionStore } from '@/stores/session'
import { computed, onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { ArrowRight } from '@lucide/vue'
import { listMyApplications, withdrawApplication } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { applicationStatuses, taskCategories } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import { useQueryChoice } from '@/composables/useQueryChoice'
import MyShell from '@/components/account/MyShell.vue'

type AppStatus = NonNullable<Schema<'TaskApplicationView'>['status']>

const session = useSessionStore()
const { data, loading, error, load } = useRequest<Schema<'MyTaskApplicationView'>[]>()
const { busy, run } = useAction()
const filterStatus = useQueryChoice('status', Object.keys(applicationStatuses) as AppStatus[])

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
  <MyShell>
    <header class="mine-head">
      <h1 class="mine-head__title">接单申请</h1>
    </header>

    <div class="mine-chips" role="group" aria-label="按申请状态筛选">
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
        @click="filterStatus = value"
      >
        {{ label }}
      </button>
    </div>

    <LoadState
      :loading="loading"
      :error="error"
      :empty="!filteredItems.length"
      :empty-text="filterStatus ? '该状态下没有申请记录' : '你还没有提交过接单申请'"
      @retry="reload"
    >
      <div class="paper-list">
        <article v-for="{ application, task } in filteredItems" :key="application?.id" class="paper-list__row mine-row">
          <div class="mine-row__main">
            <h2 class="mine-row__title">
              <router-link v-if="task?.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
                {{ task.title }}
              </router-link>
              <template v-else>{{ task?.title }}</template>
            </h2>

            <p v-if="application?.message" class="mine-row__desc">{{ application.message }}</p>

            <p class="mine-row__meta tabular">
              <span v-if="task?.category">{{ taskCategories[task.category] }}</span>
              <span v-if="task?.campus">{{ task.campus }}</span>
              <span v-if="application?.createdAt">申请于 {{ formatDateTime(application.createdAt) }}</span>
            </p>
          </div>

          <div class="mine-row__side">
            <DisplayLabel :value="application?.status" :labels="applicationStatuses" />
            <div class="mine-row__actions">
              <TaskReward :type="task?.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" />
              <router-link
                v-if="application?.status === 'ACCEPTED' && task?.currentFulfillmentId && task.providerId === session.identity?.id"
                class="action-link card-control"
                :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
              >
                查看进展 <ArrowRight :size="13" aria-hidden="true" />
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
          </div>
        </article>
      </div>
    </LoadState>
  </MyShell>
</template>

