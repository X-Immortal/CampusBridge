<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, PlusCircle } from '@lucide/vue'
import { addEvidence, addEvidenceImages, getDispute, getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { isFulfillmentParticipant } from '@/composables/task/taskState'
import { disputeRulings, disputeStatuses } from '@/constants/governance'
import { fulfillmentRoles } from '@/constants/task'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'
import TextAndImagesDialog from '@/components/task/TextAndImagesDialog.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.disputeId))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: fulfillmentData, load: loadFulfillment } = useRequest<Schema<'FulfillmentDetailView'>>()
const { data: taskDetail, load: loadTaskDetail } = useRequest<Schema<'TaskListItemView'>>()
const { busy, run } = useAction()
const dialog = ref(false)
const dispute = computed(() => data.value?.dispute)
const fulfillment = computed(() => fulfillmentData.value?.fulfillment?.id === dispute.value?.fulfillmentId ? fulfillmentData.value?.fulfillment : undefined)
const taskSummary = computed(() => fulfillmentData.value?.task)
const task = computed(() => taskDetail.value?.id === dispute.value?.taskId ? taskDetail.value : undefined)

const isRequester = computed(() => !!session.identity && fulfillment.value?.requesterId === session.identity.id)
const peerId = computed(() => {
  if (!session.identity || !fulfillment.value) return undefined
  if (fulfillment.value.requesterId === session.identity.id) return fulfillment.value.providerId
  if (fulfillment.value.providerId === session.identity.id) return fulfillment.value.requesterId
  return undefined
})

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

const mayAddEvidence = computed(() => dispute.value?.status === 'OPEN' && !!fulfillment.value && isFulfillmentParticipant(fulfillment.value, session.identity?.id))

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
      <router-link
        v-if="dispute?.fulfillmentId && !loading && !error"
        class="crumb-back"
        :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }"
      >
        <ArrowLeft :size="15" aria-hidden="true" />
        返回本次协作
      </router-link>
      <router-link v-if="dispute?.taskId" class="crumb-link" :to="{ name: 'task-detail', params: { taskId: dispute.taskId } }">
        任务说明
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="dispute" class="detail-columns">
        <article class="paper-surface detail-reading dispute-doc">
          <header class="dispute-doc__head">
            <div class="actions">
              <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
              <DisplayLabel :value="dispute.ruling" :labels="disputeRulings" />
              <span class="muted tabular">争议 #{{ dispute.id }}</span>
            </div>
            <h1 class="section-title">{{ taskSummary?.title || task?.title ? `履约争议 · ${taskSummary?.title || task?.title}` : '履约争议与举证' }}</h1>
          </header>

          <div class="dispute-doc__body">
            <div v-if="fulfillment" class="participants-grid">
              <div class="participant-box">
                <span class="participant-box__role">发布者</span>
                <TaskParticipant
                  :user-id="fulfillment.requesterId"
                  :name="fulfillment.requesterName"
                  :reputation="task?.requesterReputation"
                />
              </div>
              <div class="participant-box">
                <span class="participant-box__role">接单者</span>
                <TaskParticipant
                  :user-id="fulfillment.providerId"
                  :name="fulfillment.providerName"
                  :reputation="fulfillment.providerId === task?.providerId ? task?.providerReputation : undefined"
                />
              </div>
            </div>

            <el-descriptions :column="1" border>
              <el-descriptions-item v-if="dispute.initiatorRole" label="发起角色">
                {{ fulfillmentRoles[dispute.initiatorRole] }}
              </el-descriptions-item>
              <el-descriptions-item label="发起时间">
                <span class="tabular">{{ formatDateTime(dispute.createdAt) }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="争议说明">
                <div class="preserve-lines">{{ dispute.reason }}</div>
              </el-descriptions-item>
              <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明">
                <div class="preserve-lines">{{ dispute.rulingNote }}</div>
              </el-descriptions-item>
              <el-descriptions-item v-if="dispute.handledAt" label="裁决时间">
                <span class="tabular">{{ formatDateTime(dispute.handledAt) }}</span>
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </article>

        <aside class="browse-rail" aria-label="争议操作">
          <section class="paper-surface side-panel">
            <div class="side-panel__section">
              <div class="rail-state">
                <span class="muted">当前状态</span>
                <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
              </div>
              <p v-if="dispute.status === 'OPEN'" class="side-panel__hint">
                争议期间暂停自动确认，裁决前可补充举证。
              </p>
              <el-button v-if="mayAddEvidence" type="primary" style="width: 100%" @click="dialog = true">
                <PlusCircle :size="15" style="margin-right: 4px" aria-hidden="true" />
                补充举证材料
              </el-button>
            </div>

            <div v-if="peerId" class="side-panel__foot">
              <ChatStartButton :peer-id="peerId" :context="dispute.taskId ? { type: 'TASK', id: dispute.taskId } : undefined" size="small" link />
              <div class="actions">
                <ReportButton target-type="USER" :target-id="peerId" label="举报对方" />
                <ReportButton v-if="!isRequester && dispute.taskId" target-type="TASK" :target-id="dispute.taskId" label="举报任务" />
              </div>
            </div>
          </section>
        </aside>

        <div class="detail-follow stack">
          <DisputeEvidence :images="data?.images" :user-names="userNames" />
          <CompletionSubmissions :submissions="data?.submissions" show-authors :user-names="userNames" />
          <FulfillmentHistory :history="data?.history" show-authors :user-names="userNames" />
        </div>
      </div>
    </LoadState>

    <TextAndImagesDialog
      v-model="dialog" title="补充争议证据" label="举证说明" :limit="300"
      optional-text-with-images :busy="busy" @submit="submit"
    />
  </section>
</template>

<style scoped>
.dispute-doc__head {
  display: grid;
  gap: 10px;
  padding: 22px clamp(18px, 3vw, 28px) 18px;
  border-bottom: 1px solid var(--color-border-soft);
}

.dispute-doc__body {
  display: grid;
  gap: 18px;
  padding: 20px clamp(18px, 3vw, 28px) 24px;
}

.participants-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
  gap: 12px;
}

.participant-box {
  display: grid;
  gap: 8px;
  padding: 12px 14px;
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
  background: var(--color-surface);
}

.participant-box__role {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.side-panel {
  display: grid;
}

.side-panel__section {
  display: grid;
  gap: 12px;
  padding: 18px 20px;
}

.rail-state {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.side-panel__hint {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.6;
}

.side-panel__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 20px;
  border-top: 1px solid var(--color-border-soft);
}
</style>
