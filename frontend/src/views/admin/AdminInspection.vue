<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getUserHomepage } from '@/api/account'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { matchingModes } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import TaskSummary from '@/components/task/TaskSummary.vue'

type Subject =
  | { user: Schema<'UserHomepageView'> }
  | { task: Schema<'TaskDetailView'> }

const route = useRoute()
const { data, loading, error, load } = useRequest<Subject>()
const names = computed(() => {
  const result: Record<number, string> = {}
  const f = data.value && 'task' in data.value ? data.value.task : undefined
  if (f?.requesterId && f.requesterName) result[f.requesterId] = f.requesterName
  if (f?.providerId && f.providerName) result[f.providerId] = f.providerName
  return result
})

function reload() {
  data.value = undefined
  const { userId, taskId } = route.params
  return load(async () => {
    if (userId) return { user: await getUserHomepage(Number(userId)) }
    return { task: await getTaskDetail(Number(taskId)) }
  })
}

watch(() => route.path, reload, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="查阅导航">
      <BackLink :fallback="{ name: 'admin-dashboard' }" label="运营看板" />
      <span class="muted">仅供查看</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <section v-if="data && 'user' in data" class="paper-surface task-subsection stack">
        <h1 class="section-title">{{ data.user.nickname }}的公开资料</h1>
        <TaskParticipant :user-id="data.user.userId" :name="data.user.nickname" :avatar-url="data.user.avatarUrl" :reputation="{ verified: data.user.verified }" />
        <p>{{ data.user.reviewSummary?.averageRating ? '平均评分 ' + data.user.reviewSummary.averageRating.toFixed(1) : '暂无评价' }}</p>
        <p>{{ [data.user.campus, data.user.college].filter(Boolean).join(' · ') }}</p>
        <p class="preserve-lines">{{ data.user.bio || '未填写个人简介' }}</p>
        <p v-if="data.user.skillTags?.length">技能 · {{ data.user.skillTags.join('、') }}</p>
        <p v-if="data.user.interestTags?.length">兴趣 · {{ data.user.interestTags.join('、') }}</p>
      </section>
      <template v-else-if="data && 'task' in data">
        <TaskSummary :task="data.task">
          <div class="stack stack--sm">
            <TaskReward :type="data.task.rewardType" :amount="data.task.rewardAmount" :description="data.task.rewardDescription" />
            <span>{{ [data.task.campus, data.task.location, data.task.deliveryLocation].filter(Boolean).join(' → ') }}</span>
            <span v-if="data.task.matchingMode">{{ matchingModes[data.task.matchingMode] }} · 招募截止 {{ formatDateTime(data.task.deadline) }}</span>
            <span v-if="data.task.deliveryDeadline">交付截止 {{ formatDateTime(data.task.deliveryDeadline) }}</span>
          </div>
        </TaskSummary>
        <CompletionSubmissions v-if="data.task.submissions?.length" :submissions="data.task.submissions" show-authors :user-names="names" />
        <FulfillmentHistory v-if="data.task.history?.length" :negotiations="data.task.negotiations" :history="data.task.history" show-authors :user-names="names" />
      </template>
    </LoadState>
  </article>
</template>
