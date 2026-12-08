<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getDispute, getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { disputeRulings, disputeStatuses } from '@/constants/governance'
import { fulfillmentRoles } from '@/constants/task'
import { useSessionStore } from '@/stores/session'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import DisputeRulingDialog from '@/components/admin/DisputeRulingDialog.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.id))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: fulfillmentData, load: loadFulfillment } = useRequest<Schema<'FulfillmentDetailView'>>()
const { data: taskDetail, load: loadTaskDetail } = useRequest<Schema<'TaskListItemView'>>()
const reload = () => load(() => getDispute(id.value))
const dispute = computed(() => data.value?.dispute)

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  const f = fulfillmentData.value?.fulfillment
  const t = taskDetail.value
  if (f?.requesterId && t?.requesterName) map[f.requesterId] = t.requesterName
  if (f?.providerId && t?.providerName) map[f.providerId] = t.providerName
  return map
})

watch(id, reload, { immediate: true })
watch(() => dispute.value?.fulfillmentId, fulfillmentId => {
  if (fulfillmentId) void loadFulfillment(() => getFulfillmentDetail(fulfillmentId))
}, { immediate: true })
watch(() => dispute.value?.taskId, taskId => {
  if (taskId) void loadTaskDetail(() => getTaskDetail(taskId))
  else taskDetail.value = undefined
}, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="争议导航">
      <router-link class="crumb-back" :to="{ name: 'admin-disputes' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回争议队列
      </router-link>
      <router-link v-if="dispute?.taskId" class="action-link" :to="{ name: 'task-detail', params: { taskId: dispute.taskId } }">
        查看原任务
      </router-link>
      <router-link v-if="dispute?.fulfillmentId" class="crumb-link" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }">
        查看履约页
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="data && dispute" class="stack">
        <section class="paper-surface task-subsection">
          <header class="task-subsection__heading">
            <h2>{{ fulfillmentData?.task?.title ? `履约争议 #${id} · ${fulfillmentData.task.title}` : `履约争议 #${id}` }}</h2>
            <div class="actions">
              <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
              <DisplayLabel v-if="dispute.ruling" :value="dispute.ruling" :labels="disputeRulings" />
            </div>
          </header>

          <div class="stack">
            <el-descriptions :column="2" border>
              <el-descriptions-item label="关联任务">
                <router-link v-if="dispute.taskId" class="action-link mono" :to="{ name: 'task-detail', params: { taskId: dispute.taskId } }">
                  任务 #{{ dispute.taskId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="关联履约">
                <router-link v-if="dispute.fulfillmentId" class="action-link mono" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }">
                  履约 #{{ dispute.fulfillmentId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="发起人">
                <div class="actions">
                  <DisplayLabel :value="dispute.initiatorRole" :labels="fulfillmentRoles" :dot="false" />
                  <router-link v-if="dispute.initiatorId" class="action-link" :to="{ name: 'user-profile', params: { userId: dispute.initiatorId } }">
                    {{ userNames[dispute.initiatorId] || `用户 #${dispute.initiatorId}` }}
                  </router-link>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="发起时间"><span class="tabular">{{ formatDateTime(dispute.createdAt) }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handlerId" label="经办人"><span class="mono">#{{ dispute.handlerId }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handledAt" label="裁决时间"><span class="tabular">{{ formatDateTime(dispute.handledAt) }}</span></el-descriptions-item>
              <el-descriptions-item label="发起原因" :span="2"><span class="preserve-lines">{{ dispute.reason }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明" :span="2"><span class="preserve-lines">{{ dispute.rulingNote }}</span></el-descriptions-item>
            </el-descriptions>

            <div v-if="dispute.status === 'OPEN' && dispute.handlerId === session.identity?.id">
              <DisputeRulingDialog :id="id" @decided="reload" />
            </div>
          </div>
        </section>

        <DisputeEvidence :images="data.images" :user-names="userNames" />
        <CompletionSubmissions :submissions="data.submissions" show-authors :user-names="userNames" />
        <FulfillmentHistory :history="data.history" show-authors :user-names="userNames" />
      </div>
    </LoadState>
  </article>
</template>
