<script setup lang="ts">
import { CheckCircle2, ChevronRight, CircleMinus, Clock3, FileEdit, TriangleAlert } from '@lucide/vue'
import type { RouteLocationRaw } from 'vue-router'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'

const icons = { waiting: Clock3, done: CheckCircle2, warning: TriangleAlert, closed: CircleMinus, draft: FileEdit }
defineProps<{
  to?: RouteLocationRaw
  title?: string
  peerName?: string
  peerId?: number
  note?: string
  action?: string
  progress?: string
  tone?: keyof typeof icons
  deadline?: string
  time?: string
}>()
</script>

<template>
  <article class="work-row">
    <ChatAvatar v-if="peerName" :name="peerName" :user-id="peerId" />
    <span v-else class="row-icon"><slot name="icon" /></span>
    <div class="work-info">
      <strong>
        <router-link v-if="to" class="card-link" :to="to">{{ title }}</router-link>
        <template v-else>{{ title }}</template>
      </strong>
      <div class="work-meta"><slot /></div>
      <div v-if="note" class="row-note">{{ note }}</div>
    </div>
    <div class="row-actions">
      <div class="row-state">
        <span v-if="action" class="next">{{ action }}</span>
        <span v-else class="progress" :class="tone">
          <component :is="icons[tone ?? 'waiting']" :size="14" aria-hidden="true" />
          {{ progress }}
        </span>
        <span v-if="deadline || time" class="row-time tabular" :class="{ deadline }">{{ deadline || time }}</span>
      </div>
      <ChevronRight v-if="to && !action" class="chevron" :size="15" aria-hidden="true" />
    </div>
  </article>
</template>

<style scoped>
.work-row {
  --chat-avatar-size: 44px;
  position: relative;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 16px;
  padding-block: 18px;
  color: var(--color-text);
  font-size: 1rem;
}
.work-row + .work-row { border-top: 1px solid var(--color-border-soft); }
.work-row:hover { background: var(--color-surface-hover); box-shadow: 8px 0 var(--color-surface-hover), -8px 0 var(--color-surface-hover); }
.work-row:hover .card-link { color: var(--color-brand); }
.work-info { min-width: 0; overflow-wrap: anywhere; }
.work-meta, .row-actions { display: flex; align-items: center; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.work-meta {
  --separator-gap: 10px;
  margin-top: 5px;
  flex-wrap: wrap;
  gap: 3px calc(2 * var(--separator-gap));
  overflow: clip;
  overflow-clip-margin: 4px;
}
.work-meta :deep(.reward-text), .work-meta :deep(.reward-text strong) { font: inherit; color: inherit; }
.work-meta :deep(.reward-text:not(:first-child))::before {
  content: '';
  align-self: center;
  height: .8em;
  margin-inline: calc(-1 * var(--separator-gap)) var(--separator-gap);
  border-left: 1px solid var(--color-border-ink);
}
.row-actions { gap: 14px; justify-content: flex-end; max-width: min(34cqi, 280px); text-align: right; }
.row-state { display: grid; justify-items: end; gap: 6px; }
.progress { display: inline-flex; align-items: center; gap: 7px; }
.progress svg { color: var(--color-brand); }
.progress.done svg { color: var(--color-success-text); }
.progress.closed svg, .row-time { color: var(--color-text-muted); }
.progress.warning, .progress.warning svg, .deadline { color: var(--color-warning-text); }
.chevron { color: var(--color-text-placeholder); flex: none; }
.row-time { font-size: .95em; line-height: 1.45; word-break: keep-all; text-wrap: balance; }
.next {
  text-align: center;
  color: var(--color-brand);
  background: var(--color-brand-soft);
  min-width: 86px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 6px;
}
.work-row:is(:hover, :focus-within) .next { color: white; background: var(--color-brand); }
.row-note { margin-top: 5px; font-size: var(--font-size-sm); color: var(--color-text-muted); overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.row-icon { display: inline-grid; place-items: center; color: var(--color-brand); background: var(--color-brand-soft); width: var(--chat-avatar-size); aspect-ratio: 1; border-radius: 50%; }
@container (max-width: 560px) {
  .work-row { --chat-avatar-size: 34px; gap: 10px; align-items: start; padding-block: 18px; font-size: .9rem; }
  .work-meta, .row-note, .row-actions { font-size: var(--font-size-xs); }
  .work-info > strong { display: block; text-wrap: balance; }
  .work-meta { --separator-gap: 7px; row-gap: 2px; }
  .row-actions { gap: 5px; max-width: 100px; }
  .progress { gap: 5px; }
  .progress svg, .chevron { width: 12px; }
  .row-time { font-size: .92em; }
  .next { min-width: 72px; }
  .row-note { white-space: normal; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
}
</style>
