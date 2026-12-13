<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError } from '@/api/http'
import { getUserHomepage } from '@/api/account'
import { getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { fulfillmentStatuses, matchingModes } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import TaskFulfillmentLinks from '@/components/task/TaskFulfillmentLinks.vue'
import TaskSummary from '@/components/task/TaskSummary.vue'

type Subject =
  | { user: Schema<'UserHomepageView'> }
  | { task: Schema<'TaskListItemView'> }
  | { record: Schema<'FulfillmentDetailView'> }

const route = useRoute()
const { data, loading, error, load } = useRequest<Subject>()
const record = computed(() => data.value && 'record' in data.value ? data.value.record : undefined)
const cooperation = computed(() => record.value?.fulfillment)
const names = computed(() => {
  const result: Record<number, string> = {}
  const f = cooperation.value
  if (f?.requesterId && f.requesterName) result[f.requesterId] = f.requesterName
  if (f?.providerId && f.providerName) result[f.providerId] = f.providerName
  return result
})

function reload() {
  data.value = undefined
  const { userId, taskId, fulfillmentId } = route.params
  return load(async () => {
    if (userId) return { user: await getUserHomepage(Number(userId)) }
    if (taskId) return { task: await getTaskDetail(Number(taskId)) }
    try {
      return { record: await getFulfillmentDetail(Number(fulfillmentId)) }
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) throw new Error('协作记录不存在或当前账号无权查阅。仅经办该次争议的管理员可查阅履约材料。')
      throw error
    }
  })
}

watch(() => route.path, reload, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="查阅导航">
      <BackLink :fallback="{ name: 'admin-dashboard' }" label="运营看板" />
      <span class="muted">只读查阅</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <section v-if="data && 'user' in data" class="paper-surface task-subsection stack">
        <h1 class="section-title">{{ data.user.nickname }}的公开资料</h1>
        <TaskParticipant :user-id="data.user.userId" :name="data.user.nickname" :avatar-url="data.user.avatarUrl" :reputation="data.user" />
        <p>{{ [data.user.campus, data.user.college].filter(Boolean).join(' · ') }}</p>
        <p class="preserve-lines">{{ data.user.bio || '未填写个人简介' }}</p>
        <p v-if="data.user.skillTags?.length">技能 · {{ data.user.skillTags.join('、') }}</p>
        <p v-if="data.user.interestTags?.length">兴趣 · {{ data.user.interestTags.join('、') }}</p>
      </section>
      <template v-else-if="data && 'task' in data">
        <TaskSummary :task="data.task" />
        <section class="paper-surface task-subsection stack">
          <TaskReward :type="data.task.rewardType" :amount="data.task.rewardAmount" :description="data.task.rewardDescription" />
          <p>{{ [data.task.campus, data.task.location, data.task.deliveryLocation].filter(Boolean).join(' → ') }}</p>
          <p v-if="data.task.deliveryDeadline">交付截止 {{ formatDateTime(data.task.deliveryDeadline) }}</p>
          <p v-if="data.task.matchingMode">{{ matchingModes[data.task.matchingMode] }} · 招募截止 {{ formatDateTime(data.task.deadline) }}</p>
        </section>
        <TaskFulfillmentLinks v-if="data.task.id" :task-id="data.task.id" :active-id="data.task.currentFulfillmentId" />
      </template>
      <template v-else-if="cooperation">
        <section class="paper-surface task-subsection stack">
          <header class="task-subsection__heading">
            <h1 class="section-title">{{ record?.task?.title || '协作记录' }}</h1>
            <DisplayLabel :value="cooperation.status" :labels="fulfillmentStatuses" />
          </header>
          <div class="actions">
            <router-link v-if="cooperation.requesterId" class="action-link" :to="{ name: 'admin-user', params: { userId: cooperation.requesterId } }">发布者 · {{ cooperation.requesterName }}</router-link>
            <router-link v-if="cooperation.providerId" class="action-link" :to="{ name: 'admin-user', params: { userId: cooperation.providerId } }">接单者 · {{ cooperation.providerName }}</router-link>
            <router-link v-if="cooperation.taskId" class="action-link" :to="{ name: 'admin-task', params: { taskId: cooperation.taskId } }">查看原约定</router-link>
          </div>
          <p>接单时间 · {{ formatDateTime(cooperation.acceptedAt) }}</p>
          <p v-if="record?.routeHint" class="preserve-lines">交付提示 · {{ record.routeHint }}</p>
        </section>
        <CompletionSubmissions :submissions="record?.submissions" show-authors :user-names="names" />
        <FulfillmentHistory :negotiations="record?.negotiations" :history="record?.history" show-authors :user-names="names" />
      </template>
    </LoadState>
  </article>
</template>
