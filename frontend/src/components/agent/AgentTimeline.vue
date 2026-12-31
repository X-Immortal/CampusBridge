<script setup lang="ts">
import { computed, defineAsyncComponent, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useBrowsing } from '@/stores/browsing'
import { ArrowDown } from '@lucide/vue'
import type { AgentSchema } from '@/api/agent'
import type { Conversation } from '@/composables/agent/thread'
import { formResult } from '@/composables/agent/form'
import { toolTitle } from '@/composables/agent/receipt'
import AgentReferences from './AgentReferences.vue'
import AgentFields from './AgentFields.vue'
import QuestionCard from './QuestionCard.vue'
import ApprovalPanel from './ApprovalPanel.vue'
import InlineSurface from './InlineSurface.vue'
import ToolReceipt from './ToolReceipt.vue'

const MarkdownRender = defineAsyncComponent(async () => {
  await import('markstream-vue/index.css')
  return import('markstream-vue')
})
const props = defineProps<{ thread: Conversation }>()
const { log, view, send } = props.thread
const router = useRouter()
const browsing = useBrowsing()
const scroller = ref<HTMLElement>()
const content = ref<HTMLElement>()
const blocked = computed(() => view.busy || view.stopping || !!view.error)
const canSend = computed(() => !blocked.value && (log.state === 'idle' || (log.state === 'running' && log.initiator)))
const calls = computed(() => new Map(log.items.filter(row => row.kind === 'tool_call').map(row => [row.toolCallId, row])))
const completed = computed(() => new Set(log.items.filter(row => row.kind === 'tool_result' || row.kind === 'decision').map(row => row.toolCallId)))
const questions = computed(() => new Map(log.items.filter(row => row.kind === 'question').map(row => [row.question.questionId, row])))
const pendingQuestions = computed(() => new Map(log.pending.filter(p => p.question).map(p => [p.question!.questionId, p])))
const surfaces = computed(() => new Map(log.items.filter(item => item.kind === 'surface').map(item => [item.surfaceId, item])))
const submitted = computed(() => new Set(log.items.flatMap(item => {
  const action = item.kind === 'form_reply' && item.payload
  return action && typeof action === 'object' && 'surfaceId' in action ? [action.surfaceId] : []
})))

function answer(card: AgentSchema<'QuestionCard'>, value: AgentSchema<'Answer'>) {
  const questionId = card.questionId
  const interrupt = pendingQuestions.value.get(questionId)
  if (interrupt) void send({ type: 'resume', interrupt, payload: value })
  else if (card.mode === 'async') void send({ type: 'action', action: { name: 'answer', questionId, answer: value } })
}

function reply(item: AgentSchema<'FormReply'>) {
  const { payload, questionId } = item
  if (questionId) {
    const card = questions.value.get(questionId)
    return { data: payload, labels: card && Object.fromEntries(card.question.questions.map(q => [q.id, q.prompt])) }
  }
  const id = payload && typeof payload === 'object' && 'surfaceId' in payload && payload.surfaceId
  return formResult(payload, typeof id === 'string' ? surfaces.value.get(id) : undefined)
}

function openBusinessPage(event: MouseEvent) {
  if (event.button || event.ctrlKey || event.shiftKey || event.altKey || event.metaKey) return
  const link = event.target instanceof Element ? event.target.closest<HTMLAnchorElement>('.assistant a[href]') : null
  if (!link || link.origin !== location.origin) return
  const { name, params, query, hash } = router.resolve(link.pathname + link.search + link.hash)
  if (name !== 'task-detail' && name !== 'post-detail' && name !== 'user-profile') return
  event.preventDefault()
  const target = { name, params, query, hash }
  if (!browsing.openTab(target)) void router.push(target)
}

let restoring = !view.follow
function latest() {
  restoring = false
  view.follow = true
  if (scroller.value) scroller.value.scrollTop = scroller.value.scrollHeight
}
function scroll() {
  const el = scroller.value
  if (!el || restoring) return
  view.top = el.scrollTop
  view.follow = el.scrollHeight - el.scrollTop - el.clientHeight < 40
}
async function earlier() {
  const el = scroller.value!
  const height = el.scrollHeight
  const top = el.scrollTop
  await props.thread.loadOlder()
  await nextTick()
  el.scrollTop = top + el.scrollHeight - height
}

let observer: ResizeObserver
onMounted(() => {
  const el = scroller.value!
  observer = new ResizeObserver(() => {
    if (view.follow && !view.older) latest()
    else if (restoring) {
      // Markdown 和内嵌界面异步展开后，再恢复离开前的位置。
      el.scrollTop = view.top
      if (Math.abs(el.scrollTop - view.top) < 1) restoring = false
    }
  })
  observer.observe(content.value!)
  observer.observe(el)
})
watch(() => view.follow, value => { if (value) latest() }, { flush: 'post' })
onBeforeUnmount(() => observer.disconnect())
</script>

<template>
  <div class="timeline">
    <div class="scroll" ref="scroller" @scroll="scroll" @wheel="restoring = false" @touchstart="restoring = false"
      @keydown="restoring = false" @click.capture="openBusinessPage">
      <div ref="content" class="transcript">
        <el-button v-if="view.next" link type="primary" :loading="view.older" @click="earlier">查看更早的消息</el-button>
        <template v-for="item of log.items" :key="item.itemId">
          <article v-if="item.kind === 'message' || item.kind === 'form_reply'" :class="item.role">
            <AgentReferences v-if="item.references?.length" :items="item.references" />
            <template v-if="item.kind === 'form_reply'">
              <strong>{{ item.questionId ? '我的答复' : '已提交' }}</strong>
              <AgentFields v-bind="reply(item)" />
            </template>
            <MarkdownRender v-else-if="item.role === 'assistant' && typeof item.content === 'string'"
              mode="chat" html-policy="escape" :content="item.content" :final="!log.streaming.has(item.itemId)" />
            <span v-else-if="typeof item.content === 'string'" class="text">{{ item.content }}</span>
            <template v-else>
              <template v-for="(part, i) of item.content" :key="i">
                <span v-if="part.type === 'text'" class="text">{{ part.text }}</span>
                <el-image v-else-if="part.source.type === 'data'" fit="cover" alt="对话图片" preview-teleported
                  :src="'data:' + part.source.mimeType + ';base64,' + part.source.value"
                  :preview-src-list="['data:' + part.source.mimeType + ';base64,' + part.source.value]" />
              </template>
            </template>
          </article>
          <InlineSurface v-else-if="item.kind === 'surface'" :item="item" :disabled="!canSend" :building="log.building.has(item.itemId)"
            :submitted="submitted.has(item.surfaceId)" @submit="send({ type: 'action', action: $event })" />
          <QuestionCard v-else-if="item.kind === 'question'" :card="item.question" :status="item.status"
            :disabled="item.question.mode === 'sync' ? blocked || !pendingQuestions.has(item.question.questionId) : !canSend"
            @answer="answer(item.question, $event)" />
          <ApprovalPanel v-else-if="item.kind === 'decision'" :approval="item.approval" :decision="item.decision" />
          <ToolReceipt v-else-if="item.kind === 'tool_result'" :result="item" :call="calls.get(item.toolCallId)" />
          <small v-else-if="item.kind === 'tool_call' && !completed.has(item.toolCallId)" class="muted">
            {{ toolTitle(item.name) }}{{ log.state === 'running' ? '…' : '' }}
          </small>
        </template>
        <template v-for="pending in log.pending" :key="pending.interruptId">
          <ApprovalPanel v-if="pending.approval" :approval="pending.approval" :disabled="blocked || log.state !== 'waiting'"
            :allowed="pending.allowedDecisions" @decide="send({ type: 'resume', interrupt: pending, payload: { type: $event } })" />
          <QuestionCard v-else-if="pending.question && !questions.has(pending.question.questionId)" :card="pending.question" status="pending"
            :disabled="blocked || log.state !== 'waiting'" @answer="answer(pending.question!, $event)" />
        </template>
      </div>
    </div>
    <button v-if="!view.follow" class="latest quiet-control" type="button" @click="latest"><ArrowDown :size="15" />回到最新</button>
  </div>
</template>

<style scoped>
.timeline { flex: 1; min-height: 0; position: relative; }
.scroll { height: 100%; overflow: auto; overflow-anchor: none; }
.transcript { display: flex; flex-direction: column; gap: 16px; width: min(100% - 40px, 760px); margin: 0 auto; padding: 24px 0; overflow-wrap: anywhere; }
.user { align-self: flex-end; max-width: 88%; padding: 10px 16px; border-radius: var(--radius-bubble-out); background: var(--color-brand-soft); }
.user strong { font-size: var(--font-size-sm); }
.text { display: block; white-space: pre-wrap; }
.el-image { width: 120px; height: 100px; margin: 4px; border-radius: var(--radius-control); }
.assistant { line-height: 1.75; overflow-x: auto; }
.assistant :deep(.paragraph-node) { margin-block: 0.5em; }
.assistant :deep(a) { color: var(--color-brand); text-decoration: underline; }
.assistant :deep(pre) { overflow: auto; }
.latest { position: absolute; bottom: 8px; left: 50%; transform: translateX(-50%); background: var(--color-surface); box-shadow: var(--shadow-sm); }
@media (max-width: 780px) { .transcript { width: calc(100% - 28px); } }
</style>
