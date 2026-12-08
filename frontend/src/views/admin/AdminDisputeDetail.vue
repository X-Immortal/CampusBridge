<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getDispute } from '@/api/task'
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
const reload = () => load(() => getDispute(id.value))
const dispute = computed(() => data.value?.dispute)

watch(id, reload, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="争议导航">
      <router-link class="crumb-back" :to="{ name: 'admin-disputes' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回争议队列
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <template v-if="data && dispute">
        <el-card :header="`履约争议 #${id}`">
          <div class="stack">
            <el-descriptions :column="2" border>
              <el-descriptions-item label="任务编号"><span class="mono">#{{ dispute.taskId }}</span></el-descriptions-item>
              <el-descriptions-item label="履约编号"><span class="mono">#{{ dispute.fulfillmentId }}</span></el-descriptions-item>
              <el-descriptions-item label="状态"><DisplayLabel :value="dispute.status" :labels="disputeStatuses" /></el-descriptions-item>
              <el-descriptions-item label="发起人">
                <div class="actions">
                  <DisplayLabel :value="dispute.initiatorRole" :labels="fulfillmentRoles" :dot="false" />
                  <span class="mono muted">#{{ dispute.initiatorId }}</span>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="发起时间"><span class="tabular">{{ formatDateTime(dispute.createdAt) }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handlerId" label="经办人"><span class="mono">#{{ dispute.handlerId }}</span></el-descriptions-item>
              <el-descriptions-item label="发起原因" :span="2"><span class="preserve-lines">{{ dispute.reason }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.ruling" label="裁决结果"><DisplayLabel :value="dispute.ruling" :labels="disputeRulings" /></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handledAt" label="裁决时间"><span class="tabular">{{ formatDateTime(dispute.handledAt) }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明" :span="2"><span class="preserve-lines">{{ dispute.rulingNote }}</span></el-descriptions-item>
            </el-descriptions>
            <div v-if="dispute.status === 'OPEN' && dispute.handlerId === session.identity?.id">
              <DisputeRulingDialog :id="id" @decided="reload" />
            </div>
          </div>
        </el-card>
        <DisputeEvidence :images="data.images" />
        <CompletionSubmissions :submissions="data.submissions" show-authors />
        <FulfillmentHistory :history="data.history" show-authors />
      </template>
    </LoadState>
  </article>
</template>
