<script setup lang="ts">
import type { Schema } from '@/api/types'
import { rewardTypes } from '@/constants/task'

const props = defineProps<{
  type?: Schema<'TaskView'>['rewardType']
  amount?: number | null
  description?: string | null
}>()
</script>

<template>
  <span v-if="props.type === 'POINTS'">{{ props.amount ?? '—' }} 积分</span>
  <span v-else-if="props.type === 'OFFLINE'">{{ props.description || rewardTypes.OFFLINE }}</span>
  <span v-else-if="props.type">{{ rewardTypes[props.type] }}</span>
</template>
