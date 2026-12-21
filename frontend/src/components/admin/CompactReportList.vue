<script setup lang="ts">
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { reportStatuses, reportTargets } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

defineProps<{
  groups?: Schema<'ReportGroup'>[]
  tickets?: Schema<'ReportView'>[]
  status?: Query<'reports'>['status']
  showReporter?: boolean
}>()
defineEmits<{ openTarget: [group: Schema<'ReportGroup'>] }>()
</script>

<template>
  <ul class="report-list">
    <li v-for="group in groups" :key="`${group.targetType}-${group.targetId}`">
      <header>
        <strong>{{ group.targetType && reportTargets[group.targetType] }} #{{ group.targetId }}</strong>
        <span class="tabular">{{ status === 'PENDING' ? '待处理' : '举报' }} {{ group.reportCount ?? 0 }} 条</span>
      </header>
      <p v-if="group.targetSummary">{{ group.targetSummary }}</p>
      <footer>
        <time :datetime="group.lastReportedAt" class="muted tabular">最近举报 {{ formatDateTime(group.lastReportedAt) }}</time>
        <button type="button" class="action-link" @click="$emit('openTarget', group)">
          {{ group.reportCount === 1 ? '查看证据' : '查看全部' }}
        </button>
      </footer>
    </li>
    <li v-for="ticket in tickets" :key="ticket.id">
      <header>
        <strong>工单 #{{ ticket.id }}</strong>
        <DisplayLabel :value="ticket.status" :labels="reportStatuses" />
      </header>
      <p>
        <template v-if="showReporter">
          <router-link v-if="ticket.reporterId" class="action-link" :to="{ name: 'admin-user', params: { userId: ticket.reporterId } }">
            举报人 #{{ ticket.reporterId }}
          </router-link>
        </template>
        <span v-else-if="ticket.targetType">{{ reportTargets[ticket.targetType] }} #{{ ticket.targetId }}</span>
        <span>{{ ticket.reason }}</span>
      </p>
      <footer>
        <time :datetime="ticket.createdAt" class="muted tabular">{{ formatDateTime(ticket.createdAt) }}</time>
        <router-link class="action-link" :to="{ name: 'admin-report-evidence', params: { id: ticket.id }, query: { status } }">
          {{ !showReporter && ticket.status === 'PENDING' ? '处理工单' : '查看证据' }}
        </router-link>
      </footer>
    </li>
  </ul>
</template>

<style scoped>
.report-list { list-style: none; margin: 0; padding: 0; }
li { display: grid; gap: 8px; padding-block: 14px; overflow-wrap: anywhere; }
li + li { border-top: var(--shell-border); }
header, footer, p { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 12px; margin: 0; }
header, footer { justify-content: space-between; }
header span, footer { font-size: var(--font-size-sm); }
p { color: var(--color-text-secondary); }
.action-link { min-height: 34px; }
button.action-link { border: 0; padding: 0; background: transparent; }
</style>
