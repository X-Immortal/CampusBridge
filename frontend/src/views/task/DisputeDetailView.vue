<script setup lang="ts">
import StatusBanner from '@/components/shared/StatusBanner.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDispute, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { collaborationPeer, disputePause, settlementNote } from '@/composables/task/taskState'
import { disputeRulings } from '@/constants/governance'
import { taskRoles } from '@/constants/task'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import TaskExcerpt from '@/components/task/TaskExcerpt.vue'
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
const id = computed(() => String(route.params.disputeId ?? ''))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: taskDetail, error: taskError, load: loadTaskDetail } = useRequest<Schema<'TaskDetailView'>>()
const dispute = computed(() => data.value?.dispute)
const task = computed(() => taskDetail.value?.id === dispute.value?.taskId ? taskDetail.value : undefined)

const settlement = computed(() => task.value && settlementNote(task.value))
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
  record.operatorId === image.uploaderId && record.note === image.note) ? { ...image, note: null } : image))

const userNames = computed<Record<string, string>>(() => {
  const map: Record<string, string> = {}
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
  <TaskPage title="平台处理详情"
    :fallback="dispute?.taskId ? { name: 'task-detail', params: { taskId: dispute.taskId } } : { name: 'my-tasks' }"
    :back-label="dispute?.taskId ? '返回任务' : '返回我的任务'">
    <template #tools>
      <TaskOptions v-if="peer?.id && !loading && !error" label="更多操作" :user-id="peer.id" :user-name="peer.name" :task-title="task?.title" :task-id="!isRequester ? dispute?.taskId : undefined" />
    </template>
    <LoadState skeleton="article" :loading="loading" :error="error" @retry="reload">
      <article v-if="dispute" :key="id" class="task-article case-file">
        <header>
          <div class="section-head">
            <h1>
              {{ dispute.ruling ? disputeRulings[dispute.ruling] : '平台处理中' }}
              <HelpTip v-if="open" label="平台处理期间" :text="(task ? disputePause(task) : '') + '平台作出决定前，双方都可以补充材料。'" />
            </h1>
            <DisputeEvidenceAction v-if="open && peer" :dispute-id="id" @updated="reload" />
          </div>
          <template v-if="!open">
            <p v-if="dispute.rulingNote" class="preserve-lines">{{ dispute.rulingNote }}</p>
            <p v-if="dispute.handledAt" class="muted">{{ formatDateTime(dispute.handledAt) }} 平台已处理</p>
            <p v-if="task">
              <template v-if="settlement">{{ settlement }}。</template>
              <span>{{ dispute.taskStatus === 'COMPLETED' ? '双方可以互评。' : '双方不能互评。' }}</span>
            </p>
          </template>
          <p v-if="fromOrder" class="muted">{{ task?.title }}</p>
          <BrowseLink v-else-if="dispute.taskId" class="action-link" :to="{ name: 'task-detail', params: { taskId: dispute.taskId } }">
            {{ task?.title || '查看任务' }} ↗
          </BrowseLink>
        </header>
        <StatusBanner v-if="taskError" tone="danger" :text="taskError">
          <el-button v-if="taskError && dispute.taskId" link @click="loadTaskDetail(() => getTaskDetail(dispute!.taskId!))">重新加载任务</el-button>
        </StatusBanner>
        <section>
          <div class="section-head">
            <h2>问题描述</h2>
            <span v-if="dispute.initiatorRole" class="muted">{{ dispute.initiatorId && userNames[dispute.initiatorId] || taskRoles[dispute.initiatorRole] }} 提交</span>
          </div>
          <p class="preserve-lines">{{ dispute.reason }}</p>
        </section>
        <section v-if="evidence?.length || images?.length">
          <h2>双方材料</h2>
          <div v-for="record in evidence" :key="record.id" class="evidence-note">
            <div class="section-head">
              <strong>{{ record.operatorId && userNames[record.operatorId] || '参与者' }} 补充了材料</strong>
              <time class="muted">{{ formatDateTime(record.createdAt) }}</time>
            </div>
            <p v-if="record.note" class="preserve-lines">{{ record.note }}</p>
          </div>
          <DisputeEvidence v-if="images?.length" :images="images" :user-names="userNames" />
        </section>
        <section v-if="task?.completionStandard" class="criteria">
          <h2>验收要求</h2>
          <TaskExcerpt :text="task.completionStandard" label="验收要求" :lines="3" />
        </section>
        <details v-if="data?.submissions?.length">
          <summary>提交记录</summary>
          <CompletionSubmissions :submissions="data.submissions" show-authors :user-names="userNames" />
        </details>
        <details v-if="data?.history?.length">
          <summary>任务进度</summary>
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
.evidence-note { margin-top: 16px; }
.criteria { display: grid; gap: 8px; }
details :deep(.embedded), details :deep(.progress-records) { margin-top: 10px; }
</style>
