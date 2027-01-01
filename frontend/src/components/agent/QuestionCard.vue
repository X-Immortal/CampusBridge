<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ArrowRight, Check, ChevronLeft, ChevronRight, MessageCircleQuestionMark, Pencil, X } from '@lucide/vue'
import type { AgentSchema } from '@/api/agent'

const props = defineProps<{ card: AgentSchema<'QuestionCard'>; open: boolean; disabled: boolean }>()
const emit = defineEmits<{ answer: [value: AgentSchema<'Answer'>]; close: [] }>()
const page = ref(0)
const question = computed(() => props.card.questions[page.value])
const last = computed(() => page.value === props.card.questions.length - 1)
const fields = reactive(props.card.questions.map(() => ({ selected: new Set<string>(), text: '' })))
const field = computed(() => fields[page.value])
const answer = computed(() => {
  const entries = props.card.questions.map((q, index) => {
    const { selected, text } = fields[index]
    const values = [...selected]
    if (text.trim() && !selected.has(text.trim())) values.push(text.trim())
    return [q.id, q.multiple ? values : values[0]] as const
  })
  return Object.fromEntries(entries.filter(([, value]) => value?.length))
})
const ready = computed(() => last.value ? Object.keys(answer.value).length > 0 : !!answer.value[question.value.id])

function select(option: string) {
  const { selected } = field.value
  if (selected.delete(option)) return
  if (!question.value.multiple) {
    selected.clear()
    field.value.text = ''
  }
  selected.add(option)
}

function skip() {
  field.value.text = ''
  field.value.selected.clear()
  if (last.value) emit('close')
  else page.value++
}

function enter(event: KeyboardEvent) {
  if (event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  advance()
}

function advance() {
  if (!ready.value || props.disabled) return
  if (last.value) emit('answer', answer.value)
  else page.value++
}
</script>

<template>
  <section v-if="open" class="question" aria-label="回答问题" @keydown.esc.stop="emit('close')">
    <header>
      <MessageCircleQuestionMark :size="16" /><span>问题</span>
      <nav v-if="card.questions.length > 1" aria-label="切换问题">
        <button type="button" aria-label="上一题" :disabled="!page" @click="page--"><ChevronLeft :size="16" /></button>
        第 {{ page + 1 }} 题，共 {{ card.questions.length }} 题
        <button type="button" aria-label="下一题" :disabled="last" @click="page++"><ChevronRight :size="16" /></button>
      </nav>
      <button type="button" aria-label="收起问题" @click="emit('close')"><X :size="16" /></button>
    </header>
    <div :key="page" class="body">
      <p aria-live="polite">{{ question.prompt }}<small v-if="question.multiple && question.options?.length">可多选</small></p>
      <button v-for="(option, i) in question.options" :key="option" type="button" class="option" :disabled="disabled"
        :aria-pressed="field.selected.has(option)" @click="select(option)">
        <span class="number" aria-hidden="true">{{ i + 1 }}</span>
        <span>{{ option }}</span>
        <Check v-if="field.selected.has(option)" :size="16" />
        <ArrowRight v-else-if="!question.multiple" class="arrow" :size="16" />
      </button>
    </div>
    <form @submit.prevent="advance">
      <label v-if="question.allowFreeText !== false">
        <Pencil :size="15" />
        <textarea :key="page" v-model="field.text" rows="1" maxlength="8000" :aria-label="question.prompt" :disabled="disabled"
          :placeholder="question.options?.length ? (question.multiple ? '补充其他选项…' : '或自行撰写回复') : '回复…'"
          @input="!question.multiple && field.selected.clear()"
          @keydown.enter.exact="enter" />
      </label>
      <button v-if="!last || (card.mode === 'async' && card.questions.length === 1)" type="button" class="skip" :disabled="disabled" @click="skip">跳过</button>
      <button type="submit" class="next" :disabled="!ready || disabled">{{ last ? '发送' : '下一步' }}</button>
    </form>
  </section>
</template>

<style scoped>
.question {
  display: flex;
  flex-direction: column;
  width: min(100% - 40px, 760px);
  margin: 0 auto 8px;
  max-height: min(48dvh, 56%);
  overflow-y: auto;
  padding: 10px 8px 8px;
  background: var(--color-surface-elevated);
  border: 1px solid var(--color-border-ink);
  border-radius: 22px;
  box-shadow: var(--shadow-sm);
}
header, nav, button, form, label { display: flex; align-items: center; gap: 8px; }
button { background: none; color: inherit; border: none; justify-content: center; padding: 0; }
button:disabled { opacity: .45; }
header { padding: 0 4px 0 9px; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
header > svg { flex: none; }
header span { margin-right: auto; }
nav { gap: 2px; font-size: var(--font-size-xs); font-variant-numeric: tabular-nums; }
header button { width: 28px; height: 28px; border-radius: 50%; }
header button:hover:enabled, .skip:hover:enabled { background: var(--color-surface-hover); color: var(--color-text); }
.body { overflow-y: auto; overflow-wrap: anywhere; overscroll-behavior: contain; }
p { margin: 10px 9px; font-weight: 600; white-space: pre-wrap; }
small { margin-left: 8px; font-weight: 400; color: var(--color-text-muted); }
.option { width: 100%; min-height: 36px; padding: 6px 9px; text-align: left; border-radius: 10px; }
.option:focus-visible { outline-offset: -2px; }
.number {
  flex: none;
  display: grid;
  place-items: center;
  min-width: 21px;
  height: 21px;
  border: 1px solid var(--color-border-ink);
  border-radius: 5px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}
.option svg { margin-left: auto; flex: none; color: var(--color-brand); }
.arrow { opacity: 0; }
.option:is(:hover, :focus-visible):enabled { background: var(--color-surface-hover); }
.option:is(:hover, :focus-visible):enabled .arrow { opacity: 1; }
.option[aria-pressed="true"]:enabled { color: var(--color-brand); background: var(--color-brand-soft); }
.option[aria-pressed="true"] .number { color: var(--color-text-on-primary); background: var(--color-brand); border-color: transparent; }
form { justify-content: flex-end; margin-top: 4px; padding: 6px 7px 6px 10px; border-radius: 15px; }
form:has(textarea:focus) { box-shadow: inset 0 0 0 1px var(--color-brand-light-5); }
label { flex: 1; color: var(--color-text-muted); }
label svg { flex: none; }
textarea {
  field-sizing: content;
  width: 100%;
  min-height: 1lh;
  max-height: min(4lh, 14dvh);
  padding: 0;
  border: 0;
  outline: none;
  resize: none;
  background: transparent;
  color: var(--color-text);
}
textarea::placeholder { color: var(--color-text-muted); }
form button { flex: none; border-radius: var(--radius-pill); min-height: 34px; padding: 0 12px; font-size: var(--font-size-sm); }
.skip { border: var(--card-border); color: var(--color-text-secondary); }
.next { background: var(--color-brand); color: var(--color-text-on-primary); }
.next:hover:enabled { background: var(--color-brand-hover); }
@media (max-width: 780px) {
  .question { width: calc(100% - 24px); }
  form { gap: 5px; }
  form button { padding-inline: 9px; }
}
</style>
