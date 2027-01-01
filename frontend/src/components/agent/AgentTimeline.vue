<script setup lang="ts">
import { computed, nextTick, provide, ref, watch } from 'vue'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { ArrowDown, MessageCircleQuestionMark } from '@lucide/vue'
import type { AgentSchema } from '@/api/agent'
import type { Conversation } from '@/composables/agent/thread'
import { useTimelineScroll } from '@/composables/agent/useTimelineScroll'
import { indexTimeline, turnRows } from '@/composables/agent/turns'
import RunActivity from './RunActivity.vue'
import TurnTimer from './TurnTimer.vue'
import { toolDisplay } from '@/composables/agent/receipt'
import AgentMarkdown from './AgentMarkdown.vue'
import AgentUserMessage from './AgentUserMessage.vue'
import AgentFields from './AgentFields.vue'
import QuestionCard from './QuestionCard.vue'
import ApprovalPanel from './ApprovalPanel.vue'
import { inlineSurfaces } from '@/composables/agent/surface'
import ToolReceipt from './ToolReceipt.vue'

const reducedMotion = useMediaQuery('(prefers-reduced-motion: reduce)')
const props = defineProps<{ thread: Conversation }>()
const { log, view, controls, send } = props.thread
const { scroll, latest, earlier, interrupt, moving } = useTimelineScroll(props.thread, reducedMotion)
const running = computed(() => log.state === 'running' && !view.error && !view.stopping)
const activity = computed(() => {
  if (!running.value) return
  if (log.streaming.size) return '正在回复'
  if (log.items.at(-1)?.kind === 'tool_call') return '正在处理'
  return '正在思考'
})
const index = computed(() => indexTimeline(log))
const expanded = ref(new Set<string>())
const rows = computed(() => turnRows(log, index.value, expanded.value))

provide(inlineSurfaces, {
  get: id => log.surfaces.get(id),
  submitted: id => index.value.submitted.has(id),
  get disabled() { return !controls.canSend },
  submit: action => { void send({ type: 'action', action }) }
})

async function toggle(start: string) {
  if (!expanded.value.delete(start)) expanded.value.add(start)
  await nextTick()
  scroll()
}

const activeQuestion = ref<string>()
watch(() => index.value.answerable, (cards, previous) => {
  const active = activeQuestion.value
  const sync = index.value.pendingQuestions.keys().next().value
  const latest = log.items.at(-1)
  if (active && !cards.has(active)) activeQuestion.value = sync
  if (sync && !previous?.has(sync)) activeQuestion.value = sync
  if (!activeQuestion.value && !sync && latest?.kind === 'question') {
    const id = latest.question.questionId
    if (cards.has(id) && !previous?.has(id)) activeQuestion.value = id
  }
}, { immediate: true })

function answer(card: AgentSchema<'QuestionCard'>, value: AgentSchema<'Answer'> | null) {
  const questionId = card.questionId
  const interrupt = index.value.pendingQuestions.get(questionId)
  if (interrupt) void send({ type: 'resume', interrupt, payload: value })
  else if (card.mode === 'async' && value !== null) void send({ type: 'action', action: { name: 'answer', questionId, answer: value } })
}
</script>

<template>
  <div class="timeline">
    <div class="scroll" ref="scroller" @scroll="scroll" @wheel.passive="interrupt" @pointerdown="interrupt" @keydown="interrupt">
      <div ref="content" class="transcript" :class="{ moving }">
        <el-button v-if="view.next" link type="primary" :loading="view.older" @click="earlier">查看更早的消息</el-button>
        <template v-for="item of rows" :key="item.itemId">
          <TurnTimer v-if="item.kind === 'timer'" :timer="item" :activity="item.start === log.startedAt ? activity : undefined"
            :expanded="expanded.has(item.start)" @toggle="toggle(item.start)" />
          <AgentUserMessage v-else-if="item.kind === 'form_reply'">
            <strong>{{ item.questionId ? '我的答复' : '已提交' }}</strong>
            <AgentFields v-bind="index.reply(item)" />
          </AgentUserMessage>
          <AgentUserMessage v-else-if="item.kind === 'message' && item.role === 'user'" :data-anchor="item.itemId === view.anchorId || undefined"
            :content="item.content" />
          <article v-else-if="item.kind === 'message' && typeof item.content === 'string'" class="assistant">
            <AgentMarkdown :content="item.content" :copyable="item.durationMs != null || (!item.turnStartedAt && !log.streaming.has(item.itemId))" :streaming="log.streaming.has(item.itemId)"
              :immediate="reducedMotion || view.stopping || view.canContinue || !!view.error || item !== log.items.at(-1)" />
          </article>
          <section v-else-if="item.kind === 'question'" class="prompts">
            <p v-for="question in item.question.questions" :key="question.id">{{ question.prompt }}</p>
            <button v-if="index.answerable.has(item.question.questionId) && activeQuestion !== item.question.questionId"
              class="quiet-control" type="button" :disabled="item.question.mode === 'async' && !controls.canSend"
              @click="activeQuestion = item.question.questionId">
              <MessageCircleQuestionMark :size="15" />回答问题
            </button>
            <small v-else-if="item.status === 'cancelled'" class="muted">未作答</small>
          </section>
          <ApprovalPanel v-else-if="item.kind === 'decision'" :approval="item.approval" :decision="item.decision" />
          <ToolReceipt v-else-if="item.kind === 'tool_result'" class="tool-step" :result="item" :call="index.calls.get(item.toolCallId)" />
          <small v-else-if="item.kind === 'tool_call' && log.state !== 'waiting' && !index.completedCalls.has(item.toolCallId)" class="tool-step muted"
            :class="{ running }">
            <component :is="toolDisplay(item.name).icon" :size="15" aria-hidden="true" />
            {{ toolDisplay(item.name).title }}{{ log.state === 'running' ? '…' : '' }}
          </small>
        </template>
        <RunActivity v-if="!log.startedAt && (view.busy || running)" :label="activity" />
        <template v-for="pending in log.pending" :key="pending.interruptId">
          <ApprovalPanel v-if="pending.approval" :approval="pending.approval" :disabled="!controls.canResume"
            :allowed="pending.allowedDecisions" @decide="send({ type: 'resume', interrupt: pending, payload: { type: $event } })" />
        </template>
      </div>
      <div ref="space" class="reply-space" aria-hidden="true" />
    </div>
    <button v-if="!view.follow" class="latest quiet-control" type="button" aria-label="回到最新" title="回到最新" @click="latest"><ArrowDown :size="18" /></button>
  </div>
  <QuestionCard v-for="[id, card] in index.answerable" :key="id" :card="card" :open="activeQuestion === id"
    :grouped="index.groupedQuestions.has(id)"
    :disabled="card.mode === 'sync' ? !controls.canResume : !controls.canSend"
    @close="activeQuestion = undefined" @skip="answer(card, null)" @answer="answer(card, $event)" />
</template>

<style scoped>
.timeline { flex: 1; min-height: 0; position: relative; }
.scroll { height: 100%; overflow: auto; overflow-anchor: none; }
.transcript { position: relative; display: flex; flex-direction: column; gap: 16px; width: min(100% - 40px, 760px); margin: 0 auto; padding: 24px 0 clamp(44px, 9vh, 88px); overflow-wrap: anywhere; }
.prompts { display: grid; justify-items: start; gap: 10px; }
.prompts p { margin: 0; line-height: 1.75; }
.prompts button { border-radius: var(--radius-pill); }
.reply-space { transition-property: none; }
.user + .timer, .user + .activity { margin-top: 2px; }
.moving .user[data-anchor] + :is(.timer, .activity) { opacity: 0; }
.timer, .activity { transition: opacity 180ms ease-out; }
small.tool-step { display: flex; align-items: center; gap: 6px; }
.tool-step + .tool-step { margin-top: -12px; }
@media (prefers-reduced-motion: no-preference) and (forced-colors: none) {
  .tool-step.running {
    align-self: flex-start;
    mask-image: linear-gradient(105deg, #000 35%, rgb(0 0 0 / 65%) 50%, #000 65%);
    mask-size: 250% 100%;
    animation: shimmer 1.8s ease-in-out infinite;
  }
  @keyframes shimmer { from { mask-position: 100% 0; } to { mask-position: 0 0; } }
}
strong { font-size: var(--font-size-sm); }
.assistant { line-height: 1.75; overflow-x: auto; }
.assistant :deep(.markstream-vue) {
  --ms-font-sans: var(--font-sans);
  --ms-font-mono: var(--font-mono);
  --fade-duration: 120ms;
}
.assistant :deep(.paragraph-node) { margin-block: 0.5em; }
.assistant :deep(li .paragraph-node) { margin-block: 0; }
.assistant :deep(a) { color: var(--color-brand); text-decoration: none; }
.assistant :deep(a:is(:hover, :focus-visible)) {
  text-decoration: underline dashed 1px;
  text-underline-offset: 0.18em;
}
.assistant :deep(pre) { overflow: auto; }
.latest { position: absolute; bottom: 14px; left: 50%; transform: translateX(-50%); width: 32px; height: 32px; padding: 0; border-radius: 50%; background: var(--color-surface); box-shadow: var(--shadow-sm); }
@media (max-width: 780px) { .transcript { width: calc(100% - 28px); } }
</style>
