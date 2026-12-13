<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'

defineProps<{
  to?: RouteLocationRaw
  title?: string
  peerName?: string
  peerId?: number
  note?: string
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
    <div class="row-actions"><slot name="actions" /></div>
  </article>
</template>

<style scoped>
.work-row {
  --chat-avatar-size: 40px;
  position: relative;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 15px;
  padding: 15px 8px;
  margin-inline: -8px;
  color: var(--color-text);
  font-size: .96rem;
}
.work-row + .work-row { border-top: 1px solid var(--color-border-soft); }
.work-row:hover { background: var(--color-surface-hover); }
.work-row:hover .card-link { color: var(--color-brand); }
.work-info { min-width: 0; overflow-wrap: anywhere; }
.work-meta, .row-actions { display: flex; align-items: center; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.work-meta { margin-top: 5px; flex-wrap: wrap; gap: 3px 12px; }
.work-meta :deep(.reward-text), .work-meta :deep(.reward-text strong) { font: inherit; color: inherit; }
.row-actions { gap: 12px; justify-content: flex-end; }
.row-actions :slotted(.progress) { display: inline-flex; align-items: center; gap: 4px; max-width: 12em; overflow-wrap: anywhere; }
.row-actions :deep(svg) { flex: none; }
.row-note { margin-top: 5px; font-size: var(--font-size-sm); color: var(--color-text-muted); overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.row-icon { display: inline-grid; place-items: center; color: var(--color-brand); background: var(--color-brand-soft); width: var(--chat-avatar-size); aspect-ratio: 1; border-radius: 50%; }
@media (max-width: 650px) {
  .work-row { --chat-avatar-size: 32px; grid-template-columns: 32px minmax(0, 1fr); gap: 8px; align-items: start; }
  .row-actions { grid-column: 2; justify-content: flex-start; flex-wrap: wrap; }
  .work-meta, .row-note, .row-actions { font-size: var(--font-size-xs); }
  .work-meta { gap: 2px 8px; }
  .row-note { white-space: normal; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
}
</style>
