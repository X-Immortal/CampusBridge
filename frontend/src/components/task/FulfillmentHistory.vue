<script setup lang="ts">
import { useRouter } from 'vue-router'
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import { fulfillmentEvents, fulfillmentStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{
  history?: Schema<'FulfillmentHistoryView'>[]
  showAuthors?: boolean
  userNames?: Record<number, string>
}>()

const router = useRouter()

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
    <el-timeline v-else class="history-timeline">
      <el-timeline-item v-for="event in history" :key="event.id" :timestamp="formatDateTime(event.createdAt)">
        <div class="history-row">
          <div class="actions">
            <strong>{{ fulfillmentEvents[event.eventType] }}</strong>
            <DisplayLabel v-if="event.fromStatus" :value="event.fromStatus" :labels="fulfillmentStatuses" />
            <span v-if="event.fromStatus && event.fromStatus !== event.toStatus" class="muted" aria-label="变更为">→</span>
            <DisplayLabel v-if="event.fromStatus !== event.toStatus" :value="event.toStatus" :labels="fulfillmentStatuses" />
            <template v-if="showAuthors && event.operatorId">
              <router-link
                v-if="router.hasRoute('user-profile')"
                class="crumb-link"
                :to="{ name: 'user-profile', params: { userId: event.operatorId } }"
              >
                {{ operatorLabel(event.operatorId) }}
              </router-link>
              <span v-else class="muted">{{ operatorLabel(event.operatorId) }}</span>
            </template>
          </div>
          <p v-if="event.note" class="preserve-lines history-note">{{ event.note }}</p>
        </div>
      </el-timeline-item>
    </el-timeline>
  </section>
</template>

<style scoped>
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
