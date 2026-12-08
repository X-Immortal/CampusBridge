<script setup lang="ts">
import { Coins, HeartHandshake, Wallet } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { rewardTypes } from '@/constants/task'

const props = defineProps<{
  type?: Schema<'TaskView'>['rewardType']
  amount?: number | null
  description?: string | null
}>()
</script>

<template>
  <span v-if="props.type === 'POINTS'" class="reward-badge tabular">
    <Coins :size="13" aria-hidden="true" />
    {{ props.amount ?? '—' }} 积分
  </span>
  <span v-else-if="props.type === 'OFFLINE'" class="reward-badge reward-badge--neutral">
    <Wallet :size="13" aria-hidden="true" />
    {{ props.description || rewardTypes.OFFLINE }}
  </span>
  <span v-else-if="props.type === 'FREE'" class="reward-badge reward-badge--free">
    <HeartHandshake :size="13" aria-hidden="true" />
    {{ rewardTypes.FREE }}
  </span>
</template>
