<script setup lang="ts">
import { useRoute } from 'vue-router'
import { Lock } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import TaskParticipant from './TaskParticipant.vue'

const route = useRoute()
defineProps<{ task: Schema<'TaskListItemView'> }>()
</script>

<template>
  <article class="paper-surface task-doc">
    <header class="task-doc__head">
      <h1 class="task-doc__title">{{ task.title }}</h1>
      <div class="task-doc__byline">
        <DisplayLabel :value="task.status" :labels="taskStatuses" />
        <span v-if="task.category" class="task-doc__meta">{{ taskCategories[task.category] }}</span>
        <span v-if="task.createdAt" class="task-doc__meta tabular">· 发布于 {{ formatDateTime(task.createdAt) }}</span>
      </div>
    </header>

    <div class="task-doc__body">
      <section class="doc-section">
        <h2 class="doc-section__title">任务说明</h2>
        <p class="preserve-lines prose-text doc-section__text">{{ task.description }}</p>
      </section>

      <section class="doc-section">
        <h2 class="doc-section__title">交付标准</h2>
        <p class="preserve-lines prose-text doc-section__text">{{ task.completionStandard }}</p>
      </section>

      <section v-if="task.routeHint" class="route-callout">
        <div class="route-callout__head">
          <Lock :size="13" aria-hidden="true" />
          <strong>路线与交付私密提示</strong>
          <span class="route-callout__note">{{ route.meta.admin ? '仅限经办争议时查阅' : '仅发布者、接单者和争议经办人可见' }}</span>
        </div>
        <p class="preserve-lines route-callout__body">{{ task.routeHint }}</p>
      </section>

      <section class="doc-section doc-participants">
        <div class="participant-col">
          <span class="doc-section__title">发布者</span>
          <TaskParticipant :user-id="task.requesterId" :name="task.requesterName" :reputation="task.requesterReputation" />
        </div>
        <div v-if="task.providerId" class="participant-col">
          <span class="doc-section__title">接单者</span>
          <TaskParticipant :user-id="task.providerId" :name="task.providerName" :reputation="task.providerReputation" />
        </div>
      </section>

      <slot />
    </div>
  </article>
</template>

<style scoped>
.task-doc__head {
  display: grid;
  gap: 10px;
  padding: 24px 28px 18px;
  border-bottom: 1px solid var(--color-border-soft);
}

.task-doc__byline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.task-doc__meta {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-doc__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--color-text);
}

.task-doc__body {
  padding: 22px 28px;
  display: grid;
  gap: 22px;
}

.doc-section {
  display: grid;
  gap: 8px;
}

.doc-section + .doc-section {
  padding-top: 18px;
  border-top: 1px solid var(--color-border-soft);
}

.doc-section__title {
  margin: 0;
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.doc-section__text {
  margin: 0;
}

.route-callout {
  display: grid;
  gap: 6px;
  padding: 12px 16px;
  background: var(--color-surface);
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-xs);
}

.route-callout__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
  font-size: var(--font-size-xs);
  color: var(--color-brand);
}

.route-callout__note {
  color: var(--color-text-muted);
  margin-inline-start: auto;
}

.route-callout__body {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  line-height: 1.6;
}

.doc-participants {
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
  gap: 16px 24px;
}

.participant-col {
  display: grid;
  gap: 8px;
}

@media (max-width: 640px) {
  .task-doc__head,
  .task-doc__body {
    padding-inline: 18px;
  }
}
</style>
