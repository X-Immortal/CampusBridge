<script setup lang="ts">
import { CheckCircle2, Lock, MapPin, Navigation, ShieldCheck } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import TaskParticipant from './TaskParticipant.vue'

defineProps<{ task: Schema<'TaskListItemView'> }>()
</script>

<template>
  <el-card>
    <div class="task-brief stack">
      <header class="task-brief__head">
        <div class="actions">
          <DisplayLabel :value="task.category" :labels="taskCategories" :dot="false" />
          <DisplayLabel :value="task.matchingMode" :labels="matchingModes" tone="neutral" :dot="false" />
          <DisplayLabel :value="task.status" :labels="taskStatuses" />
        </div>
        <h1 class="task-brief__title">{{ task.title }}</h1>
        <p v-if="task.createdAt" class="task-brief__time tabular">
          发布于 {{ formatDateTime(task.createdAt) }}
        </p>
      </header>

      <div class="task-brief__section">
        <h2 class="task-brief__label">任务说明</h2>
        <p class="preserve-lines prose-text task-brief__desc">{{ task.description }}</p>
      </div>

      <div class="facts-grid">
        <div class="fact-item" :class="{ 'fact-item--full': !task.deliveryLocation }">
          <span class="fact-item__label">
            <MapPin :size="14" aria-hidden="true" />
            {{ task.category === 'ERRAND' ? '取件地点' : '任务地点' }}
          </span>
          <strong class="fact-item__value">{{ [task.campus, task.location].filter(Boolean).join(' · ') || '—' }}</strong>
        </div>

        <div v-if="task.deliveryLocation" class="fact-item">
          <span class="fact-item__label">
            <Navigation :size="14" aria-hidden="true" />
            送达地点
          </span>
          <strong class="fact-item__value">{{ task.deliveryLocation }}</strong>
        </div>

        <div class="fact-item fact-item--full">
          <span class="fact-item__label">
            <CheckCircle2 :size="14" aria-hidden="true" />
            交付标准
          </span>
          <p class="preserve-lines fact-item__text">{{ task.completionStandard }}</p>
          <span v-if="task.requiresProof" class="proof-hint">
            <ShieldCheck :size="13" aria-hidden="true" />
            发布者建议交付时附带图片凭证
          </span>
        </div>
      </div>

      <div v-if="task.routeHint" class="route-callout">
        <div class="route-callout__head">
          <Lock :size="14" aria-hidden="true" />
          <strong>路线与交付私密提示</strong>
          <span class="route-callout__note">仅发布者与当前活跃履约接单者可见</span>
        </div>
        <p class="preserve-lines route-callout__body">{{ task.routeHint }}</p>
      </div>

      <div class="participants-grid">
        <div class="participant-box">
          <span class="participant-box__role">任务发布者</span>
          <TaskParticipant :user-id="task.requesterId" :name="task.requesterName" :reputation="task.requesterReputation" />
        </div>
        <div v-if="task.providerId" class="participant-box">
          <span class="participant-box__role">当前接单者</span>
          <TaskParticipant :user-id="task.providerId" :name="task.providerName" :reputation="task.providerReputation" />
        </div>
      </div>

      <slot />
    </div>
  </el-card>
</template>

<style scoped>
.task-brief__head {
  display: grid;
  gap: 10px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--color-border-soft);
}

.task-brief__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--color-text);
}

.task-brief__time {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-brief__section {
  display: grid;
  gap: 8px;
}

.task-brief__label {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-muted);
}

.task-brief__desc {
  margin: 0;
}

.facts-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.fact-item {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
}

.fact-item--full {
  grid-column: 1 / -1;
}

.fact-item__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.fact-item__value {
  font-size: var(--font-size-sm);
  color: var(--color-text);
  font-weight: 600;
}

.fact-item__text {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  line-height: 1.65;
}

.proof-hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-brand);
}

.route-callout {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
  background: var(--color-brand-soft);
  border: 1px solid var(--color-brand-border);
  border-radius: var(--radius-control);
}

.route-callout__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
  font-size: var(--font-size-sm);
  color: var(--color-brand);
}

.route-callout__note {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  margin-inline-start: auto;
}

.route-callout__body {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  line-height: 1.65;
}

.participants-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 260px), 1fr));
  gap: 12px;
  padding-top: 4px;
}

.participant-box {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
}

.participant-box__role {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

@media (max-width: 640px) {
  .facts-grid {
    grid-template-columns: 1fr;
  }
}
</style>
