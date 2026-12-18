<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDispute, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { collaborationPeer, settlementNote } from '@/composables/task/taskState'
import { disputeRulings } from '@/constants/governance'
import { taskRoles } from '@/constants/task'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import TaskPage from '@/components/task/TaskPage.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import DisputeEvidenceAction from '@/components/task/DisputeEvidenceAction.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const id = computed(() => Number(route.params.disputeId))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: taskDetail, error: taskError, load: loadTaskDetail } = useRequest<Schema<'TaskDetailView'>>()
const dispute = computed(() => data.value?.dispute)
const task = computed(() => taskDetail.value?.id === dispute.value?.taskId ? taskDetail.value : undefined)

const isRequester = computed(() => task.value?.myRole === 'REQUESTER')
const peer = computed(() => task.value && collaborationPeer(task.value))
const fromOrder = computed(() => {
  const back = router.options.history.state.back
  return typeof back === 'string' && isCollaborationLocation(router.resolve(back), dispute.value?.taskId)
})
const open = computed(() => dispute.value?.status === 'OPEN')
const evidence = computed(() => data.value?.history?.filter(item => item.eventType === 'DISPUTE_EVIDENCE_ADDED' && item.note))
// 上传图片时同一份说明也会写入履约记录，正文只展示一次。
const images = computed(() => data.value?.images?.map(image => evidence.value?.some(record =>
  record.operatorId === image.uploaderId && record.note === image.note) ? { ...image, note: undefined } : image))

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  if (task.value?.requesterId && task.value.requesterName) {
    map[task.value.requesterId] = task.value.requesterName
  }
  if (task.value?.providerId && task.value.providerName) {
    map[task.value.providerId] = task.value.providerName
  }
  return map
})

function reload() {
  return load(() => getDispute(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
watch(data, value => {
  const taskId = value?.dispute?.taskId
  taskDetail.value = undefined
  if (taskId) void loadTaskDetail(() => getTaskDetail(taskId))
})
</script>

<template>
  <TaskPage title="争议详情"
    :fallback="dispute?.taskId ? { name: 'task-detail', params: { taskId: dispute.taskId } } : { name: 'my-tasks' }"
    :back-label="dispute?.taskId ? '本次协作' : '我的任务'">
    <template #tools>
      <TaskOptions v-if="peer?.id && !loading && !error" label="更多争议操作" :user-id="peer.id" :task-id="!isRequester ? dispute?.taskId : undefined" />
    </template>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="dispute" :key="id" class="task-article case-file">
        <header>
          <div class="section-head">
            <h1>{{ dispute.ruling ? disputeRulings[dispute.ruling] : '等待平台裁决' }}</h1>
            <DisputeEvidenceAction v-if="open && peer" :dispute-id="id" @updated="reload" />
          </div>
          <p v-if="open">自动验收和结算已暂停，裁决前双方都可以补充材料。</p>
          <template v-else>
            <p v-if="dispute.rulingNote" class="preserve-lines">{{ dispute.rulingNote }}</p>
            <p v-if="dispute.handledAt" class="muted">{{ formatDateTime(dispute.handledAt) }} 裁决</p>
            <p v-if="task">
              {{ settlementNote(task) }}
              <span>{{ dispute.taskStatus === 'COMPLETED' ? '任务已完成，双方可互评。' : '任务已取消，双方不能互评。' }}</span>
            </p>
          </template>
          <p v-if="fromOrder" class="muted">{{ task?.title }}</p>
          <router-link v-else-if="dispute.taskId" class="action-link" :to="{ name: 'task-detail', params: { taskId: dispute.taskId } }">
            {{ task?.title || '查看本次协作' }} ↗
          </router-link>
        </header>
        <el-alert v-if="taskError" type="error" :title="taskError" :closable="false">
          <el-button v-if="taskError && dispute.taskId" link @click="loadTaskDetail(() => getTaskDetail(dispute!.taskId!))">重试加载任务</el-button>
        </el-alert>
        <section>
          <div class="section-head">
            <h2>争议原因</h2>
            <span v-if="dispute.initiatorRole" class="muted">{{ dispute.initiatorId && userNames[dispute.initiatorId] || taskRoles[dispute.initiatorRole] }} 发起</span>
          </div>
          <p class="preserve-lines">{{ dispute.reason }}</p>
        </section>
        <section class="evidence">
          <h2>双方材料</h2>
          <p v-if="!evidence?.length && !data?.images?.length" class="muted">暂无补充材料</p>
          <div v-for="record in evidence" :key="record.id" class="evidence-note">
            <div class="section-head">
              <strong>{{ record.operatorId && userNames[record.operatorId] || '参与者' }} 补充了材料</strong>
              <time class="muted">{{ formatDateTime(record.createdAt) }}</time>
            </div>
            <p v-if="record.note" class="preserve-lines">{{ record.note }}</p>
          </div>
          <DisputeEvidence v-if="images?.length" :images="images" :user-names="userNames" />
        </section>
        <details v-if="task?.completionStandard || data?.submissions?.length">
          <summary>核对交付约定与凭证</summary>
          <p v-if="task?.completionStandard" class="preserve-lines">{{ task.completionStandard }}</p>
          <CompletionSubmissions v-if="data?.submissions?.length" :submissions="data.submissions" show-authors :user-names="userNames" />
        </details>
        <details>
          <summary>进度记录</summary>
          <FulfillmentHistory :negotiations="task?.negotiations" :history="data?.history" show-authors :user-names="userNames" />
        </details>
      </article>
    </LoadState>
  </TaskPage>
</template>

<style scoped>
.case-file { display: grid; grid-template-columns: minmax(0, 1fr); gap: 20px; overflow-wrap: anywhere; }
header { border-bottom: 1px solid var(--color-border-soft); padding-bottom: 18px; }
h2 { margin: 0; font-size: var(--font-size-base); }
p { margin: 8px 0; line-height: 1.75; }
.section-head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.evidence { padding-block: 16px; border-block: 1px solid var(--color-border-soft); }
.evidence-note { margin-top: 16px; }
details :deep(.progress-records) { margin-top: 10px; }
</style>
