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
  <span
    v-if="type"
    class="reward-text"
    :class="{
      'reward-text--paid': type === 'ONLINE',
      'reward-text--offline': type === 'OFFLINE',
      'reward-text--free': type === 'FREE',
      'reward-text--large': large
    }"
  >
    <strong v-if="type === 'ONLINE' && amount != null" class="tabular">
      <span class="reward-text__currency">¥</span>{{ amount }}
    </strong>
    <span v-else-if="type === 'ONLINE'">线上支付</span>
    <span v-else-if="type === 'OFFLINE'" :title="description || undefined">线下协商</span>
    <span v-else>无偿互助</span>
  </span>
</template>

<style scoped>
.reward-text {
  display: inline-flex;
  align-items: baseline;
  font-weight: 650;
  line-height: 1.25;
  white-space: nowrap;
}

.reward-text--paid {
  color: var(--color-brand);
}

.reward-text--paid strong {
  font-size: 1.24em;
  font-weight: 800;
  letter-spacing: -0.03em;
}

.reward-text__currency {
  font-size: 0.78em;
  font-weight: 700;
  margin-right: 1px;
}

.reward-text--offline {
  color: var(--color-gold);
  font-size: var(--font-size-sm);
}

.reward-text--free {
  color: var(--color-success-text);
  font-size: var(--font-size-sm);
}

.reward-text--large {
  font-size: 1.45rem;
}
</style>
