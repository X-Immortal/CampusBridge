<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowLeft, ArrowRight, ChevronDown, Hand } from '@lucide/vue'
import type { AgentSchema } from '@/api/agent'
import type { PendingApproval } from '@/composables/agent/turns'
import AgentFields from './AgentFields.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'

const props = defineProps<{ requests: PendingApproval[]; disabled: boolean }>()
defineEmits<{ decide: [interrupt: PendingApproval, decision: AgentSchema<'ApprovalDecision'>] }>()

const selected = ref<string>()
const expanded = ref<string>()
const page = computed(() => Math.max(0, props.requests.findIndex(item => item.interruptId === selected.value)))
const current = computed(() => props.requests[page.value])
const approval = computed(() => current.value.approval)
const title = computed(() => !approval.value.target && typeof approval.value.summary.title === 'string' ? approval.value.summary.title : '')
const fields = computed(() => {
  const { summary, target } = approval.value
  return Object.entries(summary)
    .filter(([key]) => {
      if (!target) return key !== 'title' || !title.value
      if (key === 'parentReplyId') return target.type !== 'reply'
      return !key.endsWith('Id') || !Object.hasOwn(target, key)
    })
    .sort(([a], [b]) => Number(b.endsWith('Id')) - Number(a.endsWith('Id')))
})
const open = computed(() => expanded.value === current.value.interruptId)
const preview = computed(() => {
  const entries = fields.value.slice(0, 3)
  let truncated = entries.length < fields.value.length
  const data = Object.fromEntries(entries.map(([key, value]) => {
    if (typeof value === 'string' && value.length > 80) {
      truncated = true
      return [key, value.slice(0, 80) + '…']
    }
    return [key, value]
  }))
  return { data, truncated }
})
</script>

<template>
  <section :key="current.interruptId" class="approval" aria-label="操作确认">
    <header>
      <Hand :size="16" aria-hidden="true" />操作确认
      <nav v-if="requests.length > 1" aria-label="切换待确认操作">
        <button type="button" aria-label="上一项" :disabled="!page" @click="selected = requests[page - 1].interruptId">
          <ArrowLeft :size="15" />
        </button>
        {{ page + 1 }}/{{ requests.length }}
        <button type="button" aria-label="下一项" :disabled="page === requests.length - 1" @click="selected = requests[page + 1].interruptId">
          <ArrowRight :size="15" />
        </button>
      </nav>
    </header>
    <div class="body">
      <strong>允许助手{{ approval.actionTitle }}<BusinessReference v-if="approval.target" :item="approval.target" wrap /><template v-else-if="title">「{{ title }}」</template>吗？</strong>
      <p>{{ approval.riskSummary }}</p>
      <div v-if="fields.length" class="preview">
        <AgentFields :data="open ? Object.fromEntries(fields) : preview.data" />
        <button v-if="preview.truncated" type="button" :aria-expanded="open" @click="expanded = open ? undefined : current.interruptId">
          {{ open ? '收起' : '展开全部' }}<ChevronDown :size="14" />
        </button>
      </div>
    </div>
    <footer>
      <button v-if="!current.allowedDecisions || current.allowedDecisions.includes('reject')" type="button"
        class="quiet-control" :disabled="disabled" @click="$emit('decide', current, 'reject')">拒绝</button>
      <button v-if="!current.allowedDecisions || current.allowedDecisions.includes('approve')" type="button"
        class="allow" :disabled="disabled" @click="$emit('decide', current, 'approve')">同意</button>
    </footer>
  </section>
</template>

<style scoped>
.approval {
  display: flex;
  flex-direction: column;
  width: min(100% - 40px, 760px);
  margin: 0 auto 8px;
  max-height: min(48dvh, 56%);
  padding: 12px 16px 10px;
  gap: 8px;
  background: var(--color-surface-elevated);
  border: 1px solid var(--color-border-ink);
  border-left: 3px solid var(--color-warning-border);
  border-radius: 20px;
  box-shadow: var(--shadow-sm);
}
header, nav, footer, button { display: flex; align-items: center; gap: 8px; font-size: var(--font-size-sm); }
header { color: var(--color-text-secondary); }
header > svg { color: var(--color-warning); }
nav { margin-left: auto; gap: 2px; font-size: var(--font-size-xs); font-variant-numeric: tabular-nums; }
nav button, .preview button { padding: 0; justify-content: center; border: none; background: none; color: inherit; }
nav button { width: 28px; height: 28px; border-radius: 50%; }
nav button:hover:enabled { background: var(--color-surface-hover); }
button:disabled { opacity: .45; }
.body { overflow-y: auto; overflow-wrap: anywhere; overscroll-behavior: contain; }
strong { display: block; text-wrap: balance; font-weight: 600; }
p { margin: 3px 0 0; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.preview { margin-top: 10px; padding: 10px 12px; background: var(--color-surface-subtle); border-radius: 12px; }
.preview :deep(dl) { margin: 0; }
.preview button { margin: 6px 0 0 auto; gap: 3px; color: var(--color-text-muted); }
.preview button:hover { color: var(--color-brand); }
.preview button[aria-expanded="true"] svg { transform: rotate(180deg); }
footer { justify-content: flex-end; }
footer button { border-radius: var(--radius-pill); min-height: 34px; padding: 0 16px; }
.allow { color: var(--color-text-on-primary); background: var(--color-brand); border: none; }
.allow:hover:enabled { background: var(--color-brand-hover); }
@media (max-width: 780px) {
  .approval { width: calc(100% - 24px); padding-inline: 12px; }
}
</style>
