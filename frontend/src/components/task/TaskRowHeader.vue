<script setup lang="ts">
import { CheckCircle2, ChevronRight, ChevronDown, ChevronUp, CircleDot, CircleMinus, Clock3, FileEdit, TriangleAlert } from '@lucide/vue'
import { useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { canExpandCollaboration } from '@/composables/task/taskOverview'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'

const icons = { pending: CircleDot, waiting: Clock3, done: CheckCircle2, warning: TriangleAlert, closed: CircleMinus, draft: FileEdit }
export interface TaskRowProps {
  to?: RouteLocationRaw
  applicants?: number
  expandable?: boolean
  title?: string
  peerName?: string
  peerId?: number
  note?: string
  progress?: string
  tone?: keyof typeof icons
  deadline?: string
  time?: string
}
const props = defineProps<TaskRowProps & { expanded?: boolean; toggleId?: number }>()
const route = useRoute()
const router = useRouter()

function toggleRow(event: MouseEvent) {
  if (!props.toggleId || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return
  if (!props.expanded && !canExpandCollaboration()) return
  event.preventDefault()
  void router.replace({ query: { ...route.query, expandedTask: props.expanded ? undefined : String(props.toggleId) } })
}
</script>

<template>
  <header class="row-header" :class="{ standalone: !to, expanded }">
    <ChatAvatar v-if="peerName" :name="peerName" :user-id="peerId" />
    <span v-else class="row-icon"><slot name="icon" /></span>
    <div class="work-info">
      <strong v-if="to">
        <router-link :to="to" class="card-link" :aria-expanded="toggleId ? expanded : undefined"
          @click.capture="toggleRow">{{ title }}</router-link>
      </strong>
      <h1 v-else>{{ title }}</h1>
      <div class="work-meta"><slot /></div>
      <div v-if="note" class="row-note">{{ note }}</div>
    </div>
    <div class="row-actions">
      <div class="row-state">
        <router-link v-if="applicants" class="progress pending card-control candidates" :to="{ name: 'task-candidates', params: { taskId: applicants } }">
          <CircleDot :size="14" aria-hidden="true" /> {{ progress }}
        </router-link>
        <span v-else class="progress" :class="tone">
          <component :is="icons[tone ?? 'waiting']" :size="14" aria-hidden="true" />
          {{ progress }}
        </span>
        <span v-if="deadline || time" class="row-time tabular" :class="{ deadline }">{{ deadline || time }}</span>
      </div>
      <ChevronUp v-if="expanded" class="chevron" :size="15" aria-hidden="true" />
      <template v-else-if="to">
        <ChevronDown v-if="toggleId" class="chevron expand" :size="15" aria-hidden="true" />
        <ChevronRight class="chevron" :class="{ mobile: toggleId }" :size="15" aria-hidden="true" />
      </template>
    </div>
  </header>
</template>

<style scoped>
.row-header {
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
h1 { font-size: 1.125rem; margin: 0; line-height: 1.45; }
.expanded { padding-bottom: 12px; }
.standalone { padding: 0 0 18px; }
.candidates:hover { text-decoration: underline; text-underline-offset: 4px; }
.mobile { display: none; }
@media (max-width: 580px) {
  .expand { display: none; }
  .mobile { display: block; }
}
.row-header:not(.expanded, .standalone):hover { background: var(--color-surface-hover); box-shadow: 8px 0 var(--color-surface-hover), -8px 0 var(--color-surface-hover); }
.row-header:hover .card-link { color: var(--color-brand); }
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
.work-meta :deep(:is(.reward-text, .payment):not(:first-child))::before {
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
.progress.pending { color: var(--color-brand); font-weight: 600; }
.progress.done svg { color: var(--color-success-text); }
.progress.closed svg, .row-time { color: var(--color-text-muted); }
.progress.warning, .progress.warning svg, .deadline { color: var(--color-warning-text); }
.chevron { color: var(--color-text-placeholder); flex: none; pointer-events: none; }
.expanded .chevron { color: var(--color-brand); }
.row-time { font-size: .95em; line-height: 1.45; word-break: keep-all; text-wrap: balance; }
.row-note { margin-top: 5px; font-size: var(--font-size-sm); color: var(--color-text-muted); overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.row-icon { display: inline-grid; place-items: center; color: var(--color-brand); background: var(--color-brand-soft); width: var(--chat-avatar-size); aspect-ratio: 1; border-radius: 50%; }
@container (max-width: 560px) {
  .row-header { --chat-avatar-size: 34px; grid-template-columns: auto minmax(0, 1fr); gap: 6px 10px; align-items: start; padding-block: 18px; font-size: .9rem; }
  .work-meta, .row-note, .row-actions { font-size: var(--font-size-xs); }
  .work-info > strong { display: block; text-wrap: balance; }
  .work-meta { --separator-gap: 7px; row-gap: 2px; }
  .row-actions { grid-column: 2; justify-content: start; text-align: left; max-width: none; }
  .row-state { display: flex; flex-wrap: wrap; gap: 4px 10px; }
  .chevron { position: absolute; right: 0; top: calc(50% - 7px); }
  .row-header:not(.standalone) { padding-right: 18px; }
  .standalone { padding-top: 0; row-gap: 14px; }
  .standalone .row-actions { grid-column: 1 / -1; font-size: var(--font-size-sm); }
  h1 { font-size: 1rem; }
  .progress { gap: 5px; }
  .progress svg, .chevron { width: 12px; }
  .row-time { font-size: .92em; }
  .row-note { white-space: normal; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
}
</style>
