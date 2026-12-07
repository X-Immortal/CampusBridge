<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import { fulfillmentEvents, fulfillmentStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

defineProps<{ history?: Schema<'FulfillmentHistoryView'>[]; showAuthors?: boolean }>()
</script>

<template>
  <el-card>
    <template #header>履约历史</template>
    <el-empty v-if="!history?.length" description="暂无履约记录" />
    <el-timeline v-else>
      <el-timeline-item v-for="event in history" :key="event.id" :timestamp="formatDateTime(event.createdAt)">
        <div class="actions">
          <strong>{{ fulfillmentEvents[event.eventType] }}</strong>
          <DisplayLabel v-if="event.fromStatus" :value="event.fromStatus" :labels="fulfillmentStatuses" />
          <span v-if="event.fromStatus && event.fromStatus !== event.toStatus" aria-label="变更为">→</span>
          <DisplayLabel v-if="event.fromStatus !== event.toStatus" :value="event.toStatus" :labels="fulfillmentStatuses" />
          <span v-if="showAuthors && event.operatorId" class="muted">操作人 #{{ event.operatorId }}</span>
        </div>
        <p v-if="event.note" class="preserve-lines">{{ event.note }}</p>
      </el-timeline-item>
    </el-timeline>
  </el-card>
</template>
