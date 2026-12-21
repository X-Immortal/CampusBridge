<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getTaskDetail, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import TaskReviewForm from '@/components/task/TaskReviewForm.vue'
import { useRequest } from '@/composables/useRequest'
import { taskActions, collaborationPeer } from '@/composables/task/taskState'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import TaskPage from '@/components/task/TaskPage.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskByline from '@/components/task/TaskByline.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const taskLink = computed(() => ({ name: 'task-detail', params: { taskId: id.value } }))
const { data, loading, error, load } = useRequest<{
  detail: Schema<'TaskDetailView'>
  reviewed: boolean
}>()
const peer = computed(() => data.value && collaborationPeer(data.value.detail))

function reload() {
  const taskId = id.value
  return load(async () => {
    const detail = await getTaskDetail(taskId)
    if (!taskActions(detail).review) {
      throw new Error('任务完成后，双方可以互相评价。')
    }
    const reviews = await listReviews(taskId)
    return { detail, reviewed: reviews.some(review => review.reviewerId === session.identity?.id) }
  })
}

function returnToTask() {
  const back = router.options.history.state.back
  if (typeof back === 'string' && isCollaborationLocation(router.resolve(back), id.value)) router.back()
  else void router.replace(taskLink.value)
}

watch([id, () => session.identity?.id], () => {
  void reload()
}, { immediate: true })
</script>

<template>
  <TaskPage title="评价" :fallback="taskLink" back-label="这次合作">
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="data" class="task-article">
        <h1>{{ data.detail.title }}</h1>
        <TaskByline v-if="peer" :role="peer.role" :name="peer.name" :user-id="peer.id" :reputation="peer.reputation" />
        <p v-if="data.reviewed">你已评价过这次合作。<BrowseLink class="action-link" :to="taskLink">查看评价</BrowseLink></p>
        <TaskReviewForm v-else :key="id" :task-id="id" cancelable @cancel="returnToTask" @updated="returnToTask" />
      </article>
    </LoadState>
  </TaskPage>
</template>

<style scoped>
.task-article { max-width: 720px; }
.task-article h1 { margin-bottom: 20px; }
p { margin: 10px 0 20px; }
</style>
