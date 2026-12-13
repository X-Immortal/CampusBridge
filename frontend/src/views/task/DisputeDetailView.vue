<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { FileText, PlusCircle } from '@lucide/vue'
import { addEvidence, addEvidenceImages, getDispute, getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { fulfillmentPeer, releaseEffect, settlementNote } from '@/composables/task/taskState'
import { disputeRulings } from '@/constants/governance'
import { fulfillmentRoles } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import TaskFrame from '@/components/task/TaskFrame.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import TextAndImagesDialog from '@/components/task/TextAndImagesDialog.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.disputeId))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: fulfillmentData, error: fulfillmentError, load: loadFulfillment } = useRequest<Schema<'FulfillmentDetailView'>>()
const { data: taskDetail, error: taskError, load: loadTaskDetail } = useRequest<Schema<'TaskListItemView'>>()
const { busy, run } = useAction()
const dialog = ref(false)
const dispute = computed(() => data.value?.dispute)
const fulfillment = computed(() => fulfillmentData.value?.fulfillment?.id === dispute.value?.fulfillmentId ? fulfillmentData.value?.fulfillment : undefined)
const taskSummary = computed(() => fulfillment.value ? fulfillmentData.value?.task : undefined)
const task = computed(() => taskDetail.value?.id === dispute.value?.taskId ? taskDetail.value : undefined)

const isRequester = computed(() => !!session.identity && fulfillment.value?.requesterId === session.identity.id)
const peer = computed(() => fulfillment.value && fulfillmentPeer(fulfillment.value, task.value, session.identity?.id))
const open = computed(() => dispute.value?.status === 'OPEN')
const evidence = computed(() => data.value?.history?.filter(item => item.eventType === 'DISPUTE_EVIDENCE_ADDED'))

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

async function submit(note: string, files: File[]) {
  const disputeId = id.value
  const request = () => files.length ? addEvidenceImages(disputeId, files, note || undefined) : addEvidence(disputeId, { note })
  if (await run(request, '举证已提交')) {
    dialog.value = false
    await reload()
  }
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
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="争议导航">
      <BackLink
        :fallback="dispute?.fulfillmentId ? { name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } } : { name: 'my-tasks' }"
        :label="dispute?.fulfillmentId ? '本次协作' : '我的任务'"
      />
      <span class="muted">争议详情</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <TaskFrame
        v-if="dispute" :key="id" :task="task ?? taskSummary" :peer="peer" :tone="open ? 'dispute' : 'done'"
        :status="open ? '争议处理中' : '已裁决'" :reward-note="settlementNote(taskSummary, fulfillment?.status)"
      >
        <template #facts><span>{{ formatDateTime(dispute.createdAt) }} 发起争议</span></template>
        <template #rail>
          <section>
            <router-link v-if="dispute.taskId" class="paper-action" :to="{ name: 'task-detail', params: { taskId: dispute.taskId } }">
              <FileText :size="15" /> 查看原任务
            </router-link>
            <router-link v-if="dispute.fulfillmentId" class="action-link" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }">
              查看本次协作
            </router-link>
            <div v-if="peer?.id" class="actions">
              <ReportButton target-type="USER" :target-id="peer.id" label="举报对方" />
              <ReportButton v-if="!isRequester && dispute.taskId" target-type="TASK" :target-id="dispute.taskId" label="举报任务" />
            </div>
          </section>
        </template>
        <el-steps :active="open ? 1 : 3" finish-status="success" simple>
          <el-step title="已发起" /><el-step title="平台处理" /><el-step title="裁决结果" />
        </el-steps>
        <section v-if="open">
          <h2>等待平台裁决</h2>
          <p>自动验收和结算已暂停，裁决前双方都可以补充材料。</p>
        </section>
        <section v-else>
          <h2>{{ dispute.ruling ? disputeRulings[dispute.ruling] : '裁决结果' }}</h2>
          <p v-if="dispute.rulingNote" class="preserve-lines">{{ dispute.rulingNote }}</p>
          <p v-if="dispute.handledAt" class="muted">{{ formatDateTime(dispute.handledAt) }} 裁决</p>
          <p v-if="fulfillment">
            <span v-if="fulfillment.status === 'WITHDRAWN' && taskSummary">裁决时{{ releaseEffect(taskSummary, campusTimestamp(dispute.handledAt)) }}，双方信用不变。</span>
            {{ settlementNote(taskSummary, fulfillment.status) }}
            <router-link v-if="fulfillment.status === 'COMPLETED'" class="action-link" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }">查看协作与评价</router-link>
            <span v-else>本次协作不能互评。</span>
          </p>
        </section>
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
        <section v-if="task?.completionStandard">
          <h2>交付标准</h2><p class="preserve-lines">{{ task.completionStandard }}</p>
        </section>
        <CompletionSubmissions v-if="data?.submissions?.length" :submissions="data.submissions" show-authors :user-names="userNames" />
        <section class="evidence">
          <div class="section-head">
            <h2>双方材料</h2>
            <el-button v-if="open && peer" :icon="PlusCircle" :disabled="busy" @click="dialog = true">补充材料</el-button>
          </div>
          <p v-if="!evidence?.length && !data?.images?.length" class="muted">暂无补充材料</p>
          <div v-for="record in evidence" :key="record.id" class="evidence-note">
            <div class="section-head">
              <strong>{{ record.operatorId && userNames[record.operatorId] || '参与者' }} 补充了材料</strong>
              <time class="muted">{{ formatDateTime(record.createdAt) }}</time>
            </div>
            <p v-if="record.note" class="preserve-lines">{{ record.note }}</p>
          </div>
          <DisputeEvidence v-if="data?.images?.length" :images="data.images" :user-names="userNames" />
        </section>
        <FulfillmentHistory :negotiations="fulfillmentData?.negotiations" :history="data?.history" show-authors :user-names="userNames" />
      </TaskFrame>
    </LoadState>

    <TextAndImagesDialog
      v-model="dialog" title="补充争议证据" label="举证说明" :limit="300"
      optional-text-with-images :busy="busy" @submit="submit"
    />
  </section>
</template>

<style scoped>
.section-head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.actions, .action-link { justify-content: center; }
.evidence { padding-block: 16px; border-block: 1px solid var(--color-border-soft); }
.evidence-note { margin-top: 16px; }
.evidence :deep(.task-subsection) { margin-top: 12px; padding: 0; border: 0; }
.evidence :deep(.task-subsection__heading) { display: none; }
</style>
