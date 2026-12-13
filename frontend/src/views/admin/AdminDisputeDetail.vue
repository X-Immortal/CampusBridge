<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAdminQueue, useCaseColumns } from '@/composables/useAdminPage'
import BackLink from '@/components/shared/BackLink.vue'
import { getDispute, getFulfillmentDetail } from '@/api/task'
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
const columns = useCaseColumns()
const returnToQueue = useAdminQueue('admin-disputes')
const session = useSessionStore()
const id = computed(() => Number(route.params.id))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: fulfillmentData, loading: fulfillmentLoading, error: fulfillmentError, load: loadFulfillment } = useRequest<Schema<'FulfillmentDetailView'>>()
const reload = () => load(() => getDispute(id.value))
const dispute = computed(() => data.value?.dispute)

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  const f = fulfillmentData.value?.fulfillment
  if (f?.requesterId && f.requesterName) map[f.requesterId] = f.requesterName
  if (f?.providerId && f.providerName) map[f.providerId] = f.providerName
  return map
})

watch(id, reload, { immediate: true })
watch(() => dispute.value?.fulfillmentId, fulfillmentId => {
  if (fulfillmentId) void loadFulfillment(() => getFulfillmentDetail(fulfillmentId))
}, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="争议导航">
      <BackLink :fallback="{ name: 'admin-disputes' }" label="返回争议队列" />
      <router-link v-if="dispute?.taskId" class="action-link" :to="{ name: 'admin-task', params: { taskId: dispute.taskId } }">
        查看原任务
      </router-link>
      <router-link v-if="dispute?.fulfillmentId" class="crumb-link" :to="{ name: 'admin-fulfillment', params: { fulfillmentId: dispute.fulfillmentId } }">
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
            <el-descriptions :column="columns" border>
              <el-descriptions-item label="关联任务">
                <router-link v-if="dispute.taskId" class="action-link mono" :to="{ name: 'admin-task', params: { taskId: dispute.taskId } }">
                  任务 #{{ dispute.taskId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="关联履约">
                <router-link v-if="dispute.fulfillmentId" class="action-link mono" :to="{ name: 'admin-fulfillment', params: { fulfillmentId: dispute.fulfillmentId } }">
                  履约 #{{ dispute.fulfillmentId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="发起人">
                <div class="actions">
                  <DisplayLabel :value="dispute.initiatorRole" :labels="fulfillmentRoles" :dot="false" />
                  <router-link v-if="dispute.initiatorId" class="action-link" :to="{ name: 'admin-user', params: { userId: dispute.initiatorId } }">
                    {{ userNames[dispute.initiatorId] || `用户 #${dispute.initiatorId}` }}
                  </router-link>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="发起时间"><span class="tabular">{{ formatDateTime(dispute.createdAt) }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handlerId" label="经办人"><span class="mono">#{{ dispute.handlerId }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handledAt" label="裁决时间"><span class="tabular">{{ formatDateTime(dispute.handledAt) }}</span></el-descriptions-item>
              <el-descriptions-item label="发起原因" :span="columns"><span class="preserve-lines">{{ dispute.reason }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明" :span="columns"><span class="preserve-lines">{{ dispute.rulingNote }}</span></el-descriptions-item>
            </el-descriptions>


          </div>
        </section>

        <LoadState :loading="fulfillmentLoading" :error="fulfillmentError" @retry="dispute.fulfillmentId && loadFulfillment(() => getFulfillmentDetail(dispute!.fulfillmentId!))">
          <div v-if="fulfillmentData" class="paper-surface task-subsection">
            <strong>本次接单双方</strong>
            <p>招募截止 {{ formatDateTime(fulfillmentData.task?.deadline) }} · 原定交付 {{ formatDateTime(fulfillmentData.task?.deliveryDeadline) }}</p>
            <p>本轮交付截止 {{ formatDateTime(fulfillmentData.fulfillment?.deliveryDeadline) }}</p>
            <p>发布者：{{ fulfillmentData.fulfillment?.requesterName || '—' }} · 接单者：{{ fulfillmentData.fulfillment?.providerName || '—' }}</p>
          </div>
        </LoadState>
        <DisputeEvidence :images="data.images" :user-names="userNames" />
        <CompletionSubmissions :submissions="data.submissions" show-authors :user-names="userNames" />
        <FulfillmentHistory :negotiations="fulfillmentData?.negotiations" :history="data.history" show-authors :user-names="userNames" />
        <div v-if="dispute.status === 'OPEN' && dispute.handlerId === session.identity?.id" class="admin-decision-bar">
          <DisputeRulingDialog :id="id" :disabled="fulfillmentLoading || !!fulfillmentError || !fulfillmentData" :task="fulfillmentData?.task" @decided="returnToQueue" @conflict="reload" />
        </div>
      </div>
    </LoadState>
  </article>
</template>
