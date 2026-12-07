<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { addEvidence, addEvidenceImages, getDispute, getFulfillmentDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { isFulfillmentParticipant } from '@/composables/task/taskState'
import { disputeRulings, disputeStatuses } from '@/constants/governance'
import { fulfillmentRoles } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import TextAndImagesDialog from '@/components/task/TextAndImagesDialog.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.disputeId))
const { data, loading, error, load } = useRequest<Schema<'DisputeView'>>()
const { data: fulfillment, load: loadFulfillment } = useRequest<Schema<'FulfillmentDetailView'>>()
const { busy, run } = useAction()
const dialog = ref(false)
const dispute = computed(() => data.value?.dispute)
const mayAddEvidence = computed(() => dispute.value?.status === 'OPEN' && (
  !session.isAdmin || (
    !!fulfillment.value?.fulfillment &&
    isFulfillmentParticipant(fulfillment.value.fulfillment, session.identity?.id)
  )
))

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
  if (session.isAdmin && fulfillmentId) void loadFulfillment(() => getFulfillmentDetail(fulfillmentId))
})
</script>

<template>
  <section class="stack">
    <nav class="nav-links" aria-label="争议导航">
      <router-link :to="{ name: 'my-fulfillments' }">我的履约</router-link>
      <router-link
        v-if="dispute?.fulfillmentId && !loading && !error"
        :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }"
      >返回履约记录</router-link>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <template v-if="dispute">
        <el-card>
          <div class="stack">
            <h1 class="section-title">履约争议 #{{ dispute.id }}</h1>
            <div class="actions">
              <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
              <DisplayLabel :value="dispute.ruling" :labels="disputeRulings" />
            </div>
            <el-descriptions :column="1" border>
              <el-descriptions-item v-if="dispute.initiatorRole" label="发起人">{{ fulfillmentRoles[dispute.initiatorRole] }}</el-descriptions-item>
              <el-descriptions-item label="发起时间">{{ formatDateTime(dispute.createdAt) }}</el-descriptions-item>
              <el-descriptions-item label="争议说明"><div class="preserve-lines">{{ dispute.reason }}</div></el-descriptions-item>
              <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明"><div class="preserve-lines">{{ dispute.rulingNote }}</div></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handledAt" label="处理时间">{{ formatDateTime(dispute.handledAt) }}</el-descriptions-item>
            </el-descriptions>
            <div v-if="mayAddEvidence" class="actions">
              <el-button type="primary" @click="dialog = true">补充举证</el-button>
            </div>
          </div>
        </el-card>
        <DisputeEvidence :images="data?.images" />
        <CompletionSubmissions :submissions="data?.submissions" />
        <FulfillmentHistory :history="data?.history" />
      </template>
    </LoadState>
    <TextAndImagesDialog
      v-model="dialog" title="补充争议证据" label="举证说明" :limit="300"
      optional-text-with-images :busy="busy" @submit="submit"
    />
  </section>
</template>
