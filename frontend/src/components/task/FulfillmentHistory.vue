<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatDateTime, noticeTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import { fulfillmentEvents, fulfillmentStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import NegotiationSummary from './NegotiationSummary.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{
  history?: Schema<'FulfillmentHistoryView'>[]
  negotiations?: Schema<'NegotiationView'>[]
  showAuthors?: boolean
  userNames?: Record<number, string>
}>()

const route = useRoute()
const requests = computed(() => new Map(props.negotiations?.map(item => [item.id, item])))
function eventLabel(event: Schema<'FulfillmentHistoryView'>) {
  const item = event.negotiationId && requests.value.get(event.negotiationId)
  if (item) {
    const kind = item.kind === 'EXTEND' ? '延期' : '解除合作'
    switch (event.eventType) {
      case 'NEGOTIATION_REQUESTED': return '申请' + kind
      case 'NEGOTIATION_ACCEPTED': return '同意' + kind
      case 'NEGOTIATION_REJECTED': return '拒绝' + kind
      case 'NEGOTIATION_WITHDRAWN': return '撤回' + kind + '申请'
      case 'NEGOTIATION_EXPIRED': return kind + '申请失效'
    }
  }
  if (!route.meta.admin) {
    switch (event.eventType) {
      case 'COMPLETION_CONFIRMED': return '验收通过'
      case 'CONFIRMATION_TIMEOUT_COMPLETED': return '系统自动验收'
      case 'PROOF_SUBMITTED': return '提交了交付凭证'
      case 'COMPLETION_REJECTED': return '退回补交'
      case 'DISPUTE_RESOLVED': return '平台已作出裁决'
    }
  }
  return fulfillmentEvents[event.eventType]
}

const expanded = ref(false)
const visible = computed(() => {
  const items = props.history ?? []
  return route.meta.admin || expanded.value || items.length <= 5 ? items : items.slice(-4)
})

function operatorLabel(userId?: number) {
  if (!userId) return ''
  return props.userNames?.[userId] || `用户 #${userId}`
}
</script>

<template>
  <section :class="route.meta.admin ? 'paper-surface task-subsection' : 'progress-records'">
    <header v-if="route.meta.admin" class="task-subsection__heading">
      <h2>履约记录</h2>
      <span v-if="history?.length" class="muted tabular">共 {{ history.length }} 条动态</span>
    </header>

    <EmptyState v-if="!history?.length" text="暂无履约记录" />
    <template v-else>
      <el-button
        v-if="visible.length < history.length"
        link type="primary" class="earlier" @click="expanded = true"
      >查看更早的 {{ history.length - visible.length }} 条记录</el-button>
      <el-timeline class="history-timeline">
        <el-timeline-item v-for="event in visible" :key="event.id" :timestamp="route.meta.admin ? formatDateTime(event.createdAt) : undefined">
          <div class="history-row">
            <div v-if="route.meta.admin" class="actions">
              <strong>{{ eventLabel(event) }}</strong>
              <DisplayLabel v-if="event.fromStatus && event.fromStatus !== event.toStatus" :value="event.fromStatus" :labels="fulfillmentStatuses" />
              <span v-if="event.fromStatus && event.fromStatus !== event.toStatus" class="muted" aria-label="变更为">→</span>
              <DisplayLabel v-if="event.fromStatus !== event.toStatus" :value="event.toStatus" :labels="fulfillmentStatuses" />
              <template v-if="showAuthors && event.operatorId">
                <router-link
                  class="crumb-link"
                  :to="{ name: 'admin-user', params: { userId: event.operatorId } }"
                >
                  {{ operatorLabel(event.operatorId) }}
                </router-link>
              </template>
            </div>
            <div v-else class="progress-event">
              <div>
                <router-link v-if="showAuthors && event.operatorId && userNames?.[event.operatorId]"
                  class="link-title" :to="{ name: 'user-profile', params: { userId: event.operatorId } }">
                  {{ operatorLabel(event.operatorId) }}
                </router-link>
                {{ eventLabel(event) }}
              </div>
              <time :datetime="event.createdAt" :title="formatDateTime(event.createdAt)">{{ noticeTime(event.createdAt) }}</time>
            </div>
            <NegotiationSummary v-if="event.negotiationId && requests.has(event.negotiationId) && event.eventType !== 'NEGOTIATION_REQUESTED'"
              history :item="requests.get(event.negotiationId)!" />
            <p v-if="event.note" class="preserve-lines history-note">{{ event.note }}</p>
          </div>
        </el-timeline-item>
      </el-timeline>
    </template>
  </section>
</template>

<style scoped>
.progress-records { padding: 8px 6px 0; }
.progress-event {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 10px;
  overflow-wrap: anywhere;
}
.progress-event time { color: var(--color-text-muted); font-size: var(--font-size-xs); }
.progress-records :deep(.el-timeline-item:last-child) { padding-bottom: 0; }
.earlier { margin-bottom: 15px; }
.history-timeline {
  padding-left: 2px;
}

.history-row {
  display: grid;
  gap: 6px;
}

.history-note {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.6;
}
</style>
