<script setup lang="ts">
import type { Schema } from '@/api/types'

defineProps<{
  type?: Schema<'TaskView'>['rewardType']
  amount?: number | null
  description?: string | null
  large?: boolean
}>()
</script>

<template>
  <span v-if="type" class="reward-text" :class="{ 'reward-text--paid': type === 'ONLINE', 'reward-text--large': large }">
    <strong v-if="type === 'ONLINE' && amount != null" class="tabular">¥{{ amount }}</strong>
    <span v-else-if="type === 'ONLINE'">线上悬赏</span>
    <span v-else-if="type === 'OFFLINE'" :title="description || undefined">线下协商</span>
    <span v-else>无偿互助</span>
  </span>
</template>

<style scoped>
.reward-text { color: var(--color-text-secondary); font-weight: 650; line-height: 1.3; white-space: nowrap; }
.reward-text--paid { color: var(--color-brand); }
.reward-text--paid strong { font-size: 1.22em; letter-spacing: -0.025em; }
.reward-text--large { font-size: 1.28rem; }
</style>
