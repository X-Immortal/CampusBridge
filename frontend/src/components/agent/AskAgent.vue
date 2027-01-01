<script setup lang="ts">
import { useRouter } from 'vue-router'
import { MessageCircleQuestionMark } from '@lucide/vue'
import { useAgentDrafts } from '@/stores/agentDrafts'
import { useSessionStore } from '@/stores/session'
import { namedReference } from '@/composables/agent/references'
import type { Reference } from '@/api/agent'

const props = defineProps<{ reference: Reference; label?: string | null; preserveEditor?: boolean }>()
const session = useSessionStore()
const drafts = useAgentDrafts()
const router = useRouter()

function ask() {
  const reference = props.reference
  if (reference.type === 'draft' && props.preserveEditor) {
    const query = { draft: reference.draftId, version: reference.draftVersion }
    window.open(router.resolve({ ...drafts.target, query }).href, '_blank', 'noopener')
    return
  }
  drafts.attach(namedReference(reference, props.label))
  void router.push(drafts.target)
}
</script>

<template>
  <button v-if="session.identity && !session.isAdmin" type="button" class="ask-agent" @click.stop="ask">
    <MessageCircleQuestionMark :size="15" aria-hidden="true" />问助手
  </button>
</template>

<style scoped>
.ask-agent { display: inline-flex; align-items: center; gap: 4px; width: fit-content; padding: 3px 0; border: 0; background: transparent; color: var(--color-brand); font-size: var(--font-size-sm); white-space: nowrap; }
.ask-agent:hover { color: var(--color-brand-hover); text-decoration: underline; }
</style>
