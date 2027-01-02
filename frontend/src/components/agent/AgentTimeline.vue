<script setup lang="ts">
import { computed, provide, ref, watch } from 'vue'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { ArrowDown, Hand, MessageCircleQuestionMark } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'
import { useTimelineScroll } from '@/composables/agent/useTimelineScroll'
import { questionAnswers } from '@/composables/agent/form'
import { indexTimeline, turnRows } from '@/composables/agent/turns'
import LoadingIndicator from '@/components/shared/LoadingIndicator.vue'
import AgentNotice from './AgentNotice.vue'
import RunActivity from './RunActivity.vue'
import TurnTimer from './TurnTimer.vue'
import { toolDisplay } from '@/composables/agent/receipt'
import AgentMarkdown from './AgentMarkdown.vue'
import AgentUserMessage from './AgentUserMessage.vue'
import AgentFields from './AgentFields.vue'
import AgentFormReply from './AgentFormReply.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'
import QuestionCard from './QuestionCard.vue'
import ApprovalPanel from './ApprovalPanel.vue'
import { conversationSurfaces } from '@/composables/agent/surface'
import ToolReceipt from './ToolReceipt.vue'

const reducedMotion = useMediaQuery('(prefers-reduced-motion: reduce)')
const props = defineProps<{ thread: Conversation }>()
const { log, view, controls, send } = props.thread
const { scroll, latest, earlier, interrupt, moving, changeLayout } = useTimelineScroll(props.thread, reducedMotion)
const running = computed(() => log.state === 'running' && view.connected && !view.error && !view.stopping)
const index = computed(() => indexTimeline(log))
const expanded = ref(new Set<string>())
const rows = computed(() => turnRows(log, index.value, expanded.value))

provide(conversationSurfaces, {
  canvas(id) {
    const { directory, switchCanvas } = props.thread.canvases
    if (directory.has(id)) return { disabled: !controls.canOpenCanvas(id), open: () => switchCanvas(id) }
  },
  inline: id => log.surfaces.get(id),
  submitted: id => index.value.submitted.has(id),
  get disabled() { return !controls.canSubmitForm },
  submit: action => { void send({ type: 'action', action }) }
})

function toggle(start: string) {
  void changeLayout(() => {
    if (!expanded.value.delete(start)) expanded.value.add(start)
  })
}

function toggleTool(event: MouseEvent) {
  if (!(event.target instanceof Element)) return
  const details = event.target.closest('.tool-step summary')?.parentElement
  if (!(details instanceof HTMLDetailsElement)) return
  event.preventDefault()
  void changeLayout(() => { details.open = !details.open })
}

const activeQuestion = ref<string>()
watch(() => index.value.pendingQuestions, (cards, previous) => {
  const active = activeQuestion.value
  const first = cards.keys().next().value
  if ((active && !cards.has(active)) || (first && !previous?.has(first))) activeQuestion.value = first
}, { immediate: true })
</script>

<template>
  <div class="timeline">
    <div class="scroll" ref="scroller" @scroll="scroll" @wheel.passive="interrupt" @pointerdown="interrupt" @keydown="interrupt">
      <div ref="content" class="transcript" :class="{ moving }" @click="toggleTool">
        <div v-if="view.next" class="earlier">
          <LoadingIndicator v-if="view.older" />
          <AgentNotice v-else-if="view.olderError" :text="view.olderError">
            <button type="button" @click="earlier">重试</button>
          </AgentNotice>
          <button v-else type="button" @click="earlier">查看更早的消息</button>
        </div>
        <template v-for="item of rows" :key="item.itemId">
          <TurnTimer v-if="item.kind === 'timer'" :timer="item" :running="item.start === log.startedAt && running"
            :expanded="expanded.has(item.start)" @toggle="toggle(item.start)" />
          <AgentUserMessage v-else-if="item.kind === 'form_reply'">
            <template v-if="item.questionId">
              <div v-for="answer in questionAnswers(item.payload, index.questions.get(item.questionId))" :key="answer.id" class="answer">
                <small v-if="answer.prompt" class="muted">{{ answer.prompt }}</small>
                <span>{{ answer.text }}</span>
              </div>
            </template>
            <AgentFormReply v-else :payload="item.payload" />
          </AgentUserMessage>
          <AgentUserMessage v-else-if="item.kind === 'message' && item.role === 'user'" :data-anchor="item.itemId === view.anchorId || undefined"
            :content="item.content" />
          <article v-else-if="item.kind === 'message' && typeof item.content === 'string'" class="assistant">
            <AgentMarkdown :content="item.content" :copyable="item.durationMs != null || (!item.turnStartedAt && !log.streaming.has(item.itemId))" :streaming="log.streaming.has(item.itemId)"
              :immediate="reducedMotion || view.stopping || view.canContinue || !!view.error || item !== log.items.at(-1)" />
          </article>
          <section v-else-if="item.kind === 'question'" class="prompts">
            <p v-for="question in item.question.questions" :key="question.id">{{ question.prompt }}</p>
            <button v-if="index.pendingQuestions.has(item.question.questionId) && activeQuestion !== item.question.questionId"
              class="quiet-control" type="button" :disabled="!controls.canResume"
              @click="activeQuestion = item.question.questionId">
              <MessageCircleQuestionMark :size="15" />回答问题
            </button>
            <small v-else-if="item.status === 'cancelled'" class="muted">已跳过</small>
          </section>
          <details v-else-if="item.kind === 'decision'" class="decision tool-step">
            <summary>
              <Hand :size="15" aria-hidden="true" />
              <span>{{ item.decision === 'approve' ? '已同意' : '已拒绝' }}</span>
              {{ item.approval.actionTitle }}
            </summary>
            <BusinessReference v-if="item.approval.target" :item="item.approval.target" wrap />
            <AgentFields v-if="Object.keys(item.approval.summary).length" :data="item.approval.summary" />
            <small class="muted">{{ item.approval.riskSummary }}</small>
          </details>
          <ToolReceipt v-else-if="item.kind === 'tool_result'" class="tool-step" :result="item" :call="index.calls.get(item.toolCallId)" />
          <small v-else-if="item.kind === 'tool_call' && log.state !== 'waiting' && !index.completedCalls.has(item.toolCallId)" class="tool-step muted"
            :class="{ running }">
            <component :is="toolDisplay(item.name).icon" :size="15" aria-hidden="true" />
            {{ toolDisplay(item.name).title }}{{ log.state === 'running' ? '…' : '' }}
          </small>
        </template>
        <small v-if="view.cancelled" class="muted" role="status">已停止</small>
        <RunActivity v-if="!log.startedAt && (view.busy || running)" />
        <button v-if="activeQuestion && index.approvals.length" class="quiet-control review" type="button"
          @click="activeQuestion = undefined">
          <Hand :size="15" />查看待确认操作（{{ index.approvals.length }}）
        </button>
      </div>
      <div ref="space" class="reply-space" aria-hidden="true" />
    </div>
    <button v-if="!view.follow" class="latest quiet-control" type="button" aria-label="回到最新" data-tip="回到最新" @click="latest"><ArrowDown :size="18" /></button>
  </div>
  <QuestionCard v-for="[id, interrupt] in index.pendingQuestions" :key="id" :card="interrupt.question"
    :open="activeQuestion === id" :disabled="!controls.canResume" @close="activeQuestion = undefined"
    @answer="send({ type: 'resume', interrupt, payload: $event })" />
  <ApprovalPanel v-if="!activeQuestion && index.approvals.length" :requests="index.approvals" :disabled="!controls.canResume"
    @decide="(interrupt, type) => send({ type: 'resume', interrupt, payload: { type } })" />
</template>

<style scoped>
.earlier { display: grid; place-items: center; min-height: 30px; }
.earlier > button { padding: 5px 12px; font-size: var(--font-size-sm); border: 0; border-radius: var(--radius-pill); color: var(--color-text-muted); background: transparent; }
.earlier > button:hover { background: var(--color-surface-hover); }
.timeline { flex: 1; min-height: 0; position: relative; container-type: inline-size; }
.scroll { height: 100%; overflow: auto; overflow-anchor: none; }
.transcript { position: relative; display: flex; flex-direction: column; gap: 16px; width: min(100% - 40px, 760px); margin: 0 auto; padding: 24px 0 clamp(44px, 9vh, 88px); overflow-wrap: anywhere; }
.answer { white-space: pre-wrap; }
.answer small { display: block; margin-bottom: 2px; }
.answer + .answer { margin-top: 12px; }
.prompts { display: grid; justify-items: start; gap: 10px; }
.prompts p { margin: 0; line-height: 1.75; }
.prompts button, .review { align-self: flex-start; border-radius: var(--radius-pill); }
.tool-step :deep(summary::before) { order: 1; }
@media (prefers-reduced-motion: no-preference) {
  .tool-step :deep(summary::before) { transition: transform 180ms ease-out; }
  :deep(:is(details.tool-step, .tool-step details)[open]::details-content) { animation: reveal 180ms cubic-bezier(.2,.75,.25,1); }
  @keyframes reveal { 0%, 50% { opacity: 0; } }
}
.decision summary:not(:hover) { color: var(--color-text-muted); }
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
