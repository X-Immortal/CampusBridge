<script setup lang="ts">
import { computed, watch } from 'vue'
import { getReportDecision } from '@/api/report'
import type { Schema } from '@/api/types'
import LoadState from '@/components/shared/LoadState.vue'
import { formatRecordTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { moderationActions, myReportStatuses, reportSeverities, reportTargets } from '@/constants/governance'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{ reportId: number; standalone?: boolean }>()
const session = useSessionStore()
const { data, loading, error, load } = useRequest<Schema<'ReportDecisionView'>>()
const reload = () => load(() => getReportDecision(props.reportId))
watch(() => props.reportId, reload, { immediate: true })

const heading = computed(() => {
  const result = data.value
  if (!props.standalone || !result?.action) return '平台回复'
  const labels = result.targetUserId === session.identity?.id ? moderationActions : myReportStatuses
  return [result.targetType && reportTargets[result.targetType], labels[result.action]].filter(Boolean).join(' · ')
})

const reply = computed(() => {
  const result = data.value
  return [
    result?.severity && reportSeverities[result.severity] + '违规',
    result?.accountDisabled && (result.targetUserId === session.identity?.id ? '你的账号已被封禁' : '被举报的账号已被封禁'),
    result?.decisionNote
  ].filter(Boolean).join(' · ')
})
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="result">
      <div class="result__heading">
        <strong>{{ !standalone && !reply ? '处理时间' : heading }}</strong>
        <time v-if="data?.handledAt" :datetime="data.handledAt" class="tabular">{{ formatRecordTime(data.handledAt) }}</time>
      </div>
      <p v-if="reply" class="preserve-lines">{{ reply }}</p>
    </div>
  </LoadState>
</template>

<style scoped>
.result { color: var(--color-text); }
.result__heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 4px 12px;
  font-size: 0.8125rem;
}
time { font-size: var(--font-size-xs); color: var(--color-text-muted); }
p { margin: 4px 0 0; }
</style>
