<script setup lang="ts">
import type { Schema } from '@/api/types'
import { rewardTypes } from '@/constants/task'

const props = defineProps<{
  type?: Schema<'TaskView'>['rewardType']
  amount?: number | null
  description?: string | null
  large?: boolean
}>()
</script>

<template>
  <span
    v-if="props.type === 'POINTS'"
    class="reward-text reward-text--escrow tabular"
    :class="{ 'reward-text--lg': large }"
  >
    <span class="reward-text__prefix">托管</span>
    <strong class="reward-text__amount">{{ props.amount ?? '—' }}</strong>
    <span class="reward-text__unit">积分</span>
  </span>
  <span
    v-else-if="props.type === 'OFFLINE'"
    class="reward-text reward-text--offline"
    :class="{ 'reward-text--lg': large }"
    :title="props.description || rewardTypes.OFFLINE"
  >
    {{ props.description ? (props.description.startsWith('线下') ? props.description : `线下 · ${props.description}`) : rewardTypes.OFFLINE }}
  </span>
  <span
    v-else-if="props.type === 'FREE'"
    class="reward-text reward-text--free"
    :class="{ 'reward-text--lg': large }"
  >
    无偿互助
  </span>
</template>

<style scoped>
.reward-text {
  display: inline-flex;
  align-items: baseline;
  gap: 3px;
  font-size: var(--font-size-sm);
  line-height: 1.4;
  white-space: nowrap;
}

.reward-text--escrow {
  color: var(--color-brand);
}

.reward-text__prefix,
.reward-text__unit {
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-secondary);
}

.reward-text__amount {
  font-size: 1.05rem;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.reward-text--lg .reward-text__amount {
  font-size: 1.6rem;
}

.reward-text--lg .reward-text__prefix,
.reward-text--lg .reward-text__unit {
  font-size: var(--font-size-sm);
}

.reward-text--offline {
  color: var(--color-text);
  font-weight: 600;
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.reward-text--lg.reward-text--offline {
  max-width: none;
  white-space: normal;
  font-size: var(--font-size-lg);
}

.reward-text--free {
  color: var(--color-text-muted);
  font-weight: 500;
}

.reward-text--lg.reward-text--free {
  font-size: var(--font-size-lg);
  color: var(--color-text-secondary);
}
</style>
