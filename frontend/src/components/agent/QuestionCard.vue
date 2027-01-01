<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ArrowLeft, ArrowRight, ChevronDown, MessageCircleQuestionMark, Pencil } from '@lucide/vue'
import type { AgentSchema } from '@/api/agent'

const props = defineProps<{ card: AgentSchema<'QuestionCard'>; open: boolean; grouped: boolean; disabled: boolean }>()
const emit = defineEmits<{ answer: [value: AgentSchema<'Answer'>]; close: []; skip: [] }>()
const page = ref(0)
const question = computed(() => props.card.questions[page.value])
const last = computed(() => page.value === props.card.questions.length - 1)
const confirmLast = computed(() => last.value && (props.card.questions.length > 1 || props.grouped))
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
const answered = computed(() => !!answer.value[question.value.id])
const ready = computed(() => last.value ? Object.keys(answer.value).length > 0 : answered.value)

function select(option: string) {
  const { selected } = field.value
  if (question.value.multiple) {
    if (!selected.delete(option)) selected.add(option)
    return
  }
  field.value.text = ''
  selected.clear()
  selected.add(option)
  if (!confirmLast.value) advance()
}

function skipPage() {
  field.value.text = ''
  field.value.selected.clear()
  if (!last.value) page.value++
  else if (!ready.value) {
    if (props.card.mode === 'sync') emit('skip')
    else emit('close')
  }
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
      <MessageCircleQuestionMark :size="16" />
      <p :key="page" aria-live="polite">{{ question.prompt }}<small v-if="question.options?.length">{{ question.multiple ? '多选' : '单选' }}</small></p>
      <nav v-if="card.questions.length > 1" aria-label="切换问题">
        <button type="button" aria-label="上一题" :disabled="!page" @click="page--"><ArrowLeft :size="15" /></button>
        {{ page + 1 }}/{{ card.questions.length }}
        <button type="button" aria-label="下一题" :disabled="last" @click="page++"><ArrowRight :size="15" /></button>
      </nav>
      <button type="button" aria-label="收起问题" title="收起并保留已填内容" @click="emit('close')">
        <ChevronDown :size="17" />
      </button>
    </header>
    <div v-if="question.options?.length" :key="page" class="body">
      <button v-for="(option, i) in question.options" :key="option" type="button" class="option" :disabled="disabled"
        :aria-pressed="field.selected.has(option)" @click="select(option)">
        <span class="number" aria-hidden="true">{{ i + 1 }}</span>
        <span>{{ option }}</span>
      </button>
    </div>
    <form @submit.prevent="advance">
      <label v-if="question.allowFreeText !== false" :class="{ filled: field.text.trim() }">
        <span v-if="question.options?.length" class="number" aria-hidden="true">{{ question.options.length + 1 }}</span>
        <Pencil v-else :size="15" />
        <textarea :key="page" v-model="field.text" rows="1" maxlength="8000" :aria-label="question.prompt" :disabled="disabled"
          :placeholder="question.options?.length ? (question.multiple ? '其他（补充）' : '其他（自填）') : '回复…'"
          @input="!question.multiple && field.selected.clear()"
          @keydown.enter.exact="enter" />
      </label>
      <button v-if="!last || answered || !ready" type="button" class="skip" :disabled="disabled" @click="skipPage">跳过</button>
      <button v-if="question.multiple || question.allowFreeText !== false || confirmLast" type="submit" class="next"
        :disabled="!ready || disabled">{{ last ? '发送' : '下一步' }}</button>
    </form>
  </section>
</template>

<style scoped>
.question {
  container-type: inline-size;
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
header { padding: 0 2px 8px 9px; color: var(--color-text-secondary); align-items: flex-start; }
header > svg { flex: none; margin-top: 6px; }
p {
  flex: 1;
  max-height: 4.5lh;
  overflow-y: auto;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  margin: 2px 0;
  color: var(--color-text);
  font-weight: 600;
}
small { margin-left: 6px; font-size: var(--font-size-xs); font-weight: 400; color: var(--color-text-muted); white-space: nowrap; }
nav { flex: none; gap: 2px; font-size: var(--font-size-xs); font-variant-numeric: tabular-nums; }
header button { flex: none; width: 28px; height: 28px; border-radius: 50%; }
header button:hover:enabled, .skip:hover:enabled { background: var(--color-surface-hover); color: var(--color-text); }
.body { overflow-y: auto; overflow-wrap: anywhere; overscroll-behavior: contain; }
.option, label { justify-content: flex-start; min-height: 34px; padding: 5px 9px; text-align: left; border-radius: 10px; }
.option { width: 100%; color: var(--color-text-secondary); }
.option + .option { margin-top: 2px; }
.option:focus-visible { outline-offset: -2px; }
.number {
  flex: none;
  display: grid;
  place-items: center;
  min-width: 19px;
  height: 19px;
  border-radius: 5px;
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}
.option[aria-pressed="false"]:hover:enabled { background: var(--color-surface-hover); }
.option[aria-pressed="true"] { color: var(--color-brand); background: var(--color-brand-soft); }
.option[aria-pressed="true"] .number, label.filled .number { color: var(--color-text-on-primary); background: var(--color-brand); }
form { justify-content: flex-end; margin-top: 3px; padding: 0 2px 1px 0; gap: 4px; }
label { flex: 1; color: var(--color-text-muted); }
label:focus-within { color: var(--color-brand); background: color-mix(in srgb, var(--color-brand-soft) 65%, transparent); }
label.filled:not(:focus-within) { background: var(--color-brand-soft); }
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
.skip { padding-inline: 8px; color: var(--color-text-secondary); }
.next { background: var(--color-brand); color: var(--color-text-on-primary); }
.next:hover:enabled { background: var(--color-brand-hover); }
@container (max-width: 440px) {
  header:has(nav) { flex-wrap: wrap; }
  header:has(nav) > svg { margin-right: auto; }
  header:has(nav) p { order: 1; flex-basis: 100%; }
}
@media (max-width: 780px) {
  .question { width: calc(100% - 24px); }
  header { gap: 4px; }
  form { gap: 2px; }
  form button { padding-inline: 8px; }
}
</style>
