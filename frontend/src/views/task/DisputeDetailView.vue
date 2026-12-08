<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, PlusCircle } from '@lucide/vue'
import { addEvidence, addEvidenceImages, getDispute, getFulfillmentDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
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
    <nav class="detail-crumb" aria-label="争议导航">
      <router-link
        v-if="dispute?.fulfillmentId && !loading && !error"
        class="crumb-back"
        :to="{ name: 'fulfillment-detail', params: { fulfillmentId: dispute.fulfillmentId } }"
      >
        <ArrowLeft :size="15" aria-hidden="true" />
        返回履约详情
      </router-link>
      <router-link class="crumb-link" :to="{ name: 'my-fulfillments' }">我的履约</router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="dispute" class="detail-split">
        <div class="detail-main stack">
          <el-card>
            <div class="stack">
              <div class="actions">
                <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
                <DisplayLabel :value="dispute.ruling" :labels="disputeRulings" />
                <span class="muted tabular">争议 #{{ dispute.id }}</span>
              </div>
              <h1 class="section-title">履约争议与举证</h1>
              <el-descriptions :column="1" border>
                <el-descriptions-item v-if="dispute.initiatorRole" label="发起角色">{{ fulfillmentRoles[dispute.initiatorRole] }}</el-descriptions-item>
                <el-descriptions-item label="发起时间"><span class="tabular">{{ formatDateTime(dispute.createdAt) }}</span></el-descriptions-item>
                <el-descriptions-item label="争议说明"><div class="preserve-lines">{{ dispute.reason }}</div></el-descriptions-item>
                <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明"><div class="preserve-lines">{{ dispute.rulingNote }}</div></el-descriptions-item>
                <el-descriptions-item v-if="dispute.handledAt" label="裁决时间"><span class="tabular">{{ formatDateTime(dispute.handledAt) }}</span></el-descriptions-item>
              </el-descriptions>
            </div>
          </el-card>
          <DisputeEvidence :images="data?.images" />
          <CompletionSubmissions :submissions="data?.submissions" />
          <FulfillmentHistory :history="data?.history" />
        </div>

        <aside class="detail-rail" aria-label="争议操作">
          <el-card header="争议状态">
            <div class="stack">
              <div class="rail-state">
                <span class="muted">当前状态</span>
                <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
              </div>
              <p class="muted" style="margin: 0; line-height: 1.6">
                争议处理期间将暂停自动确认计时并冻结托管结算；裁决前双方均可补充文字或图片举证。
              </p>
              <el-button v-if="mayAddEvidence" type="primary" style="width: 100%" @click="dialog = true">
                <PlusCircle :size="15" style="margin-right: 4px" aria-hidden="true" />
                补充举证材料
              </el-button>
            </div>
          </el-card>
        </aside>
      </div>
    </LoadState>
    <TextAndImagesDialog
      v-model="dialog" title="补充争议证据" label="举证说明" :limit="300"
      optional-text-with-images :busy="busy" @submit="submit"
    />
  </section>
</template>

<style scoped>
.rail-state {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
}
</style>
