<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatDateTime } from '@/composables/presentation'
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
  <section class="paper-surface task-subsection">
    <header class="task-subsection__heading">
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
        <el-timeline-item v-for="event in visible" :key="event.id" :timestamp="formatDateTime(event.createdAt)">
          <div class="history-row">
            <div class="actions">
              <strong>{{ eventLabel(event) }}</strong>
              <DisplayLabel v-if="event.fromStatus && event.fromStatus !== event.toStatus" :value="event.fromStatus" :labels="fulfillmentStatuses" />
              <span v-if="event.fromStatus && event.fromStatus !== event.toStatus" class="muted" aria-label="变更为">→</span>
              <DisplayLabel v-if="event.fromStatus !== event.toStatus" :value="event.toStatus" :labels="fulfillmentStatuses" />
              <template v-if="showAuthors && event.operatorId">
                <router-link
                  class="crumb-link"
                  :to="{ name: route.meta.admin ? 'admin-user' : 'user-profile', params: { userId: event.operatorId } }"
                >
                  {{ operatorLabel(event.operatorId) }}
                </router-link>
              </template>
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
