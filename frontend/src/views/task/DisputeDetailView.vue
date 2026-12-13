<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getDispute, getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentPeer, releaseEffect, settlementNote } from '@/composables/task/taskState'
import { disputeRulings } from '@/constants/governance'
import { fulfillmentRoles } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import DisputeEvidenceAction from '@/components/task/DisputeEvidenceAction.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.disputeId))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: fulfillmentData, error: fulfillmentError, load: loadFulfillment } = useRequest<Schema<'FulfillmentDetailView'>>()
const { data: taskDetail, error: taskError, load: loadTaskDetail } = useRequest<Schema<'TaskListItemView'>>()
const dispute = computed(() => data.value?.dispute)
const fulfillment = computed(() => fulfillmentData.value?.fulfillment?.id === dispute.value?.fulfillmentId ? fulfillmentData.value?.fulfillment : undefined)
const taskSummary = computed(() => fulfillment.value ? fulfillmentData.value?.task : undefined)
const task = computed(() => taskDetail.value?.id === dispute.value?.taskId ? taskDetail.value : undefined)

const isRequester = computed(() => !!session.identity && fulfillment.value?.requesterId === session.identity.id)
const peer = computed(() => fulfillment.value && fulfillmentPeer(fulfillment.value, task.value, session.identity?.id))
const open = computed(() => dispute.value?.status === 'OPEN')
const evidence = computed(() => data.value?.history?.filter(item => item.eventType === 'DISPUTE_EVIDENCE_ADDED' && item.note))
// 上传图片时同一份说明也会写入履约记录，正文只展示一次。
const images = computed(() => data.value?.images?.map(image => evidence.value?.some(record =>
  record.operatorId === image.uploaderId && record.note === image.note) ? { ...image, note: undefined } : image))

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  if (fulfillment.value?.requesterId && fulfillment.value.requesterName) {
    map[fulfillment.value.requesterId] = fulfillment.value.requesterName
  }
  if (fulfillment.value?.providerId && fulfillment.value.providerName) {
    map[fulfillment.value.providerId] = fulfillment.value.providerName
  }
  return map
})

function reload() {
  return load(() => getDispute(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
watch(() => dispute.value?.fulfillmentId, fulfillmentId => {
  fulfillmentData.value = undefined
  if (fulfillmentId) void loadFulfillment(() => getFulfillmentDetail(fulfillmentId))
}, { immediate: true })
watch(() => dispute.value?.taskId ?? taskSummary.value?.id, taskId => {
  if (taskId) void loadTaskDetail(() => getTaskDetail(taskId))
  else taskDetail.value = undefined
}, { immediate: true })
</script>

<template>
  <section class="page-article stack">
    <nav class="detail-crumb" aria-label="争议导航">
      <BackLink :fallback="dispute?.fulfillmentId ? { name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } } : { name: 'my-tasks' }"
        :label="dispute?.fulfillmentId ? '本次协作' : '我的任务'" />
      <span class="muted">争议详情</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="dispute" :key="id" class="paper-surface case-file">
        <header>
          <div class="section-head">
            <h1>{{ dispute.ruling ? disputeRulings[dispute.ruling] : '等待平台裁决' }}</h1>
            <DisputeEvidenceAction v-if="open && peer" :dispute-id="id" @updated="reload" />
          </div>
          <p v-if="open">自动验收和结算已暂停，裁决前双方都可以补充材料。</p>
          <template v-else>
            <p v-if="dispute.rulingNote" class="preserve-lines">{{ dispute.rulingNote }}</p>
            <p v-if="dispute.handledAt" class="muted">{{ formatDateTime(dispute.handledAt) }} 裁决</p>
            <p v-if="fulfillment">
              <span v-if="fulfillment.status === 'WITHDRAWN' && taskSummary">裁决时{{ releaseEffect(taskSummary, campusTimestamp(dispute.handledAt)) }}，双方信用不变。</span>
              {{ settlementNote(taskSummary, fulfillment.status) }}
              <span v-if="fulfillment.status !== 'COMPLETED'">本次协作不能互评。</span>
            </p>
          </template>
          <router-link v-if="dispute.fulfillmentId" class="action-link" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }">
            {{ taskSummary?.title || '查看本次协作' }} ↗
          </router-link>
        </header>
        <el-alert v-if="fulfillmentError || taskError" type="error" :title="fulfillmentError || taskError" :closable="false">
          <el-button v-if="fulfillmentError && dispute.fulfillmentId" link @click="loadFulfillment(() => getFulfillmentDetail(dispute!.fulfillmentId!))">重试加载协作</el-button>
          <el-button v-if="taskError && dispute.taskId" link @click="loadTaskDetail(() => getTaskDetail(dispute!.taskId!))">重试加载任务</el-button>
        </el-alert>
        <section>
          <div class="section-head">
            <h2>争议原因</h2>
            <span v-if="dispute.initiatorRole" class="muted">{{ dispute.initiatorId && userNames[dispute.initiatorId] || fulfillmentRoles[dispute.initiatorRole] }} 发起</span>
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
          <FulfillmentHistory :negotiations="fulfillmentData?.negotiations" :history="data?.history" show-authors :user-names="userNames" />
        </details>
        <div v-if="peer?.id" class="actions">
          <ReportButton :fulfillment-id="dispute.fulfillmentId" target-type="USER" :target-id="peer.id" label="举报对方" />
          <ReportButton v-if="!isRequester && dispute.taskId" :fulfillment-id="dispute.fulfillmentId" target-type="TASK" :target-id="dispute.taskId" label="举报任务" />
        </div>
      </article>
    </LoadState>
  </section>
</template>

<style scoped>
.case-file { padding: clamp(18px, 3vw, 32px); border: 0; display: grid; grid-template-columns: minmax(0, 1fr); gap: 20px; overflow-wrap: anywhere; }
header { border-bottom: 1px solid var(--color-border-soft); padding-bottom: 18px; }
h1, h2 { margin: 0; }
h1 { font-size: 21px; }
h2 { font-size: 16px; }
p { margin: 8px 0; line-height: 1.75; }
summary { color: var(--color-text-secondary); cursor: pointer; }
.section-head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.evidence { padding-block: 16px; border-block: 1px solid var(--color-border-soft); }
.evidence-note { margin-top: 16px; }
.case-file :deep(.task-subsection) { margin-top: 12px; padding: 0; border: 0; }
.evidence :deep(.task-subsection__heading) { display: none; }
</style>
