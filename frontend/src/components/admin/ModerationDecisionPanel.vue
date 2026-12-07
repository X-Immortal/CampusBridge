<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { watch } from 'vue'
import { getModerationDecision } from '@/api/admin'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { moderationActions, reportSeverities } from '@/constants/governance'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const props = defineProps<{ id: number }>()
const { data, loading, error, load } = useRequest<Schema<'ModerationDecisionView'>>()
const reload = () => load(() => getModerationDecision(props.id))

watch(() => props.id, reload, { immediate: true })
</script>

<template>
  <el-card header="处理决定">
    <LoadState :loading="loading" :error="error" @retry="reload">
      <el-descriptions v-if="data" :column="1" border>
        <el-descriptions-item label="处理结果">
          <DisplayLabel :value="data.action" :labels="moderationActions" />
        </el-descriptions-item>
        <el-descriptions-item v-if="data.severity" label="处分等级">
          <DisplayLabel :value="data.severity" :labels="reportSeverities" />
        </el-descriptions-item>
        <el-descriptions-item v-if="data.action === 'PUNISHED'" label="扣减信用分">{{ data.creditDeducted ?? 0 }}</el-descriptions-item>
        <el-descriptions-item v-if="data.action === 'PUNISHED'" label="账号禁用">{{ data.accountDisabled ? '已禁用' : '未禁用' }}</el-descriptions-item>
        <el-descriptions-item label="处理说明"><span class="preserve-lines">{{ data.decisionNote || '—' }}</span></el-descriptions-item>
        <el-descriptions-item label="处理人">{{ data.handlerId }}</el-descriptions-item>
        <el-descriptions-item label="处理时间">{{ formatDateTime(data.handledAt) }}</el-descriptions-item>
      </el-descriptions>
    </LoadState>
  </el-card>
</template>
