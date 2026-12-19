<script setup lang="ts">
import { computed } from 'vue'
import { ArrowRight, CheckCircle2, Clock3, Lock, MapPin } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineMoment } from '@/composables/presentation'
import TaskExcerpt from './TaskExcerpt.vue'

const props = defineProps<{ task: Schema<'TaskDetailView'>; folded?: boolean; working?: boolean }>()
const originText = computed(() => [props.task.campus, props.task.location].filter(Boolean).join(' · '))
const hasLocation = computed(() => Boolean(originText.value || props.task.deliveryLocation))
</script>

<template>
  <component :is="folded ? 'details' : 'section'" class="agreement" :class="{ working }">
    <summary v-if="folded">查看任务约定</summary>
    <dl v-if="hasLocation || (!working && task.deliveryDeadline)" class="terms-strip">
      <div v-if="hasLocation" class="term-item">
        <dt>
          <MapPin :size="15" aria-hidden="true" />
          <span>{{ task.deliveryLocation ? '路线' : '地点' }}</span>
        </dt>
        <dd>
          <span>{{ originText || task.deliveryLocation }}</span>
          <template v-if="originText && task.deliveryLocation">
            <ArrowRight :size="14" class="route-arrow" aria-hidden="true" />
            <span>{{ task.deliveryLocation }}</span>
          </template>
        </dd>
      </div>
      <div v-if="!working && task.deliveryDeadline" class="term-item">
        <dt>
          <Clock3 :size="15" aria-hidden="true" />
          <span>交付截止</span>
        </dt>
        <dd class="tabular" :title="formatDateTime(task.deliveryDeadline)">
          {{ formatDeadlineMoment(task.deliveryDeadline) }} 前
        </dd>
      </div>
    </dl>

    <TaskExcerpt v-if="working && task.description" :text="task.description" label="任务说明" />
    <div v-else class="task-prose preserve-lines">{{ task.description }}</div>

    <section v-if="task.completionStandard || task.requiresProof" class="acceptance-box">
      <div class="acceptance-box__head">
        <h2>
          <CheckCircle2 :size="16" aria-hidden="true" />
          验收要求
        </h2>
        <span v-if="task.requiresProof" class="proof-tag">建议附图</span>
      </div>
      <TaskExcerpt v-if="working && task.completionStandard" :text="task.completionStandard" label="验收要求" />
      <p v-else-if="task.completionStandard" class="preserve-lines">{{ task.completionStandard }}</p>
      <p v-else class="acceptance-box__fallback">交付时需提交完成说明，建议附上现场或成果图片。</p>
    </section>

    <details v-if="task.myRole && task.routeHint" class="private-hint">
      <summary>
        <Lock :size="14" aria-hidden="true" />
        <span>私密交付提示</span>
        <span class="private-hint__scope">请勿公开转发</span>
      </summary>
      <p class="preserve-lines">{{ task.routeHint }}</p>
    </details>
  </component>
</template>

<style scoped>
.agreement > * + * { margin-top: 24px; }
.agreement summary { cursor: pointer; color: var(--color-text-secondary); }
.terms-strip {
  margin: 0;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 14px 24px;
  padding: 18px 2px;
  border-block: 1px solid var(--color-divider);
}

.term-item {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.term-item dt {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.term-item dt svg {
  flex: none;
  color: var(--color-text-muted);
}

.term-item dd {
  margin: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-base);
  font-weight: 600;
  color: var(--color-text);
  line-height: 1.45;
}

.route-arrow {
  flex: none;
  color: var(--color-text-muted);
}

/* 任务说明正文 */
.task-prose {
  font-size: 0.96875rem;
  line-height: 1.85;
  color: var(--color-text);
}

/* 验收要求独立浅底块 */
.acceptance-box {
  display: grid;
  gap: 10px;
  padding: 16px 20px;
  border-radius: var(--radius-card);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
}

.acceptance-box__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.acceptance-box__head h2 {
  margin: 0;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.acceptance-box__head svg {
  color: var(--color-brand);
  flex: none;
}

.proof-tag {
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.acceptance-box p {
  margin: 0;
  font-size: var(--font-size-base);
  line-height: 1.75;
  color: var(--color-text-secondary);
}

.acceptance-box__fallback {
  color: var(--color-text-muted);
}

/* 私密交付提示折叠块 */
.private-hint {
  padding: 12px 16px;
  border-radius: var(--radius-card);
  border: 1px dashed var(--color-border-ink);
  background: var(--color-surface);
}

.private-hint summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  cursor: pointer;
  list-style: none;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
}

.private-hint summary::-webkit-details-marker {
  display: none;
}

.private-hint summary svg {
  color: var(--color-text-muted);
}

.private-hint__scope {
  margin-left: auto;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
}

.private-hint p { margin: 10px 0 0; line-height: 1.75; }
.working:not([open]) .terms-strip { border-top: 0; padding-top: 0; }
.working .acceptance-box { border: 0; }
.working > * + * { margin-top: 18px; }
@container (max-width: 560px) {
  .agreement > * + * { margin-top: 16px; }
  .terms-strip, .acceptance-box { padding-block: 14px; }
  .acceptance-box { padding-inline: 14px; }
}
</style>
