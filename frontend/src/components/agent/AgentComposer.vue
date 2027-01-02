<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, toRef } from 'vue'
import { ClickOutside as vClickOutside } from 'element-plus'
import { ArrowUp, LoaderCircle, Play, Plus, Square, X } from '@lucide/vue'
import type { Reference } from '@/composables/agent/references'
import type { Picture } from '@/composables/agent/input'
import type { Conversation } from '@/composables/agent/thread'
import type { Draft } from '@/stores/agentDrafts'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import ReferencePicker from './ReferencePicker.vue'
import AgentAddMenu from './AgentAddMenu.vue'
import AgentApprovalMode from './AgentApprovalMode.vue'
import AgentEditor from './AgentEditor.vue'

const props = defineProps<{ thread?: Conversation; draft: Draft; creating: boolean }>()
const draft = toRef(props, 'draft')
const editor = ref<InstanceType<typeof AgentEditor>>()
const emit = defineEmits<{ send: [confirmImportantActions: boolean] }>()
const initialMode = ref(true)
const confirmImportantActions = computed(() => props.thread ? props.thread.view.confirmImportantActions : initialMode.value)

function changeMode(confirm: boolean) {
  if (props.thread) void props.thread.changeMode(confirm)
  else initialMode.value = confirm
}
const fileInput = ref<HTMLInputElement>()
const menu = ref<InstanceType<typeof AgentAddMenu>>()
const adding = ref(false)
const picking = ref<Reference['type']>()
const menuOpen = computed(() => adding.value || !!editor.value?.suggestion)

function closeMenu() {
  adding.value = false
  editor.value?.dismiss()
}

function pick(kind: Reference['type']) {
  picking.value = kind
  adding.value = false
  editor.value?.beginPick()
}

function menuKey(event: KeyboardEvent) {
  if (!menu.value || event.isComposing || event.keyCode === 229 || event.shiftKey) return
  if (event.key === 'Escape' || event.key === 'Tab') closeMenu()
  else if (!menu.value.navigate(event.key)) return
  if (event.key !== 'Tab') {
    event.preventDefault()
    event.stopPropagation()
  }
}

const reading = ref(false)
const running = computed(() => props.thread?.log.state === 'running')
const waiting = computed(() => props.thread?.log.state === 'waiting')
const viewer = computed(() => props.thread?.controls.viewer)
const sending = computed(() => props.creating || props.thread?.view.busy)
const busy = computed(() => reading.value || props.creating)
const canSend = computed(() => !busy.value && (props.thread?.controls.canSend ?? true))
const hasMessage = computed(() => !!draft.value.text.trim() || !!draft.value.pictures.length)
const ready = computed(() => canSend.value && hasMessage.value && draft.value.text.length <= 8000)
const waitingHint = computed(() => {
  if (!waiting.value || !props.thread) return ''
  const pending = props.thread.log.pending
  if (!pending.some(item => item.approval)) return '直接发消息将跳过待答问题'
  return pending.some(item => item.question)
    ? '发送将拒绝操作并跳过提问'
    : '直接发消息将拒绝待确认操作'
})
const placeholder = computed(() => waitingHint.value
  ? waitingHint.value + '…'
  : running.value && !viewer.value ? '补充要求…' : '输入你的问题…')
const showStop = computed(() => props.thread?.view.stopping
  || (!hasMessage.value && (waiting.value || (running.value && !viewer.value))))
const stopLabel = computed(() => waiting.value ? '停止全部等待' : '停止')
const showContinue = computed(() => props.thread?.view.canContinue && !hasMessage.value)
const wrapped = ref(false)
const expanded = computed(() => wrapped.value || !!draft.value.pictures.length || draft.value.text.includes('](cb://'))
const measure = ref<HTMLElement>()
// Measure against the compact row even when the editor spans the full width.
const observer = new ResizeObserver(([entry]) => {
  wrapped.value = entry.contentRect.height > Math.ceil(parseFloat(getComputedStyle(entry.target).lineHeight))
})
onMounted(() => observer.observe(measure.value!))
onBeforeUnmount(() => observer.disconnect())

const sources = computed(() => draft.value.pictures.map(({ source }) => 'data:' + source.mimeType + ';base64,' + source.value))

function read(file: File) {
  return new Promise<Picture>((resolve, reject) => {
    const reader = new FileReader()
    reader.onerror = reject
    reader.onload = () => resolve({
      type: 'image', source: { type: 'data', mimeType: file.type, value: String(reader.result).split(',')[1] }
    })
    reader.readAsDataURL(file)
  })
}

async function attach(files: File[]) {
  if (!files.length || reading.value) return
  const error = files.map(imageError).find(Boolean)
  if (error) return notify('warning', error)
  const target = draft.value
  reading.value = true
  try {
    target.pictures.push(...await Promise.all(files.map(read)))
    editor.value?.focus()
  } catch { notify('error', '图片读取失败，请重新选择') }
  finally { reading.value = false }
}

function choose(event: Event) {
  const input = event.target as HTMLInputElement
  void attach(Array.from(input.files ?? []))
  input.value = ''
}

function paste(event: ClipboardEvent) {
  const images = Array.from(event.clipboardData?.files ?? []).filter(file => file.type.startsWith('image/'))
  if (images.length) {
    event.preventDefault()
    event.stopPropagation()
    void attach(images)
  }
}

function submit() {
  if (!ready.value) return
  closeMenu()
  editor.value?.focus()
  emit('send', confirmImportantActions.value)
}
</script>

<template>
  <div v-click-outside="closeMenu" class="composer">
    <AgentAddMenu v-if="menuOpen" ref="menu" :suggestion="editor?.suggestion" :reading="reading" @pick="pick"
      @image="closeMenu(); fileInput?.click()" @select="editor?.insert([$event]); editor?.focus()" />
    <div v-if="thread?.view.stopping || thread?.view.error || viewer" class="status muted" role="status">
      <span v-if="thread?.view.stopping">正在停止…</span>
      <span v-else-if="thread?.view.error">等待重新加载</span>
      <span v-else>其他窗口正在执行</span>
    </div>
    <form @submit.prevent="submit" @click.self="editor?.focus()">
      <div v-if="sources.length" class="pictures" @click.self="editor?.focus()">
        <div v-for="(src, index) of sources" :key="index">
          <el-image :src="src" :preview-src-list="sources" :initial-index="index" preview-teleported fit="cover" alt="待发送图片" />
          <button type="button" :aria-label="'移除图片 ' + (index + 1)" @click="draft.pictures.splice(index, 1); editor?.focus()"><X :size="14" /></button>
        </div>
      </div>
      <div class="entry" @paste.capture="paste" :class="{ expanded }" @click.self="editor?.focus()">
        <input ref="fileInput" type="file" multiple hidden :accept="imageAccept" @change="choose" />
        <button type="button" class="tools" aria-label="添加内容" title="添加内容" aria-haspopup="menu" :aria-expanded="menuOpen"
          @keydown="menuKey" @click="menuOpen ? closeMenu() : adding = true"><Plus :size="22" /></button>
        <AgentApprovalMode class="mode" :confirm="confirmImportantActions"
          :disabled="!canSend" @open="closeMenu" @change="changeMode" />
        <span ref="measure" class="measure" aria-hidden="true" :data-text="draft.text || placeholder" />
        <AgentEditor ref="editor" v-model="draft.text" class="editor" @submit="submit" @keydown.capture="menuKey" @focusin="adding = false"
          :placeholder="placeholder" />
        <small v-if="draft.text.length > 7500" class="muted">{{ draft.text.length }} / 8000</small>
        <button v-if="thread && showStop" class="send" type="button" :disabled="busy || !thread.controls.canStop" :aria-label="stopLabel" :title="stopLabel" @click="thread.stop()">
          <Square :size="14" fill="currentColor" />
        </button>
        <button v-else-if="thread && showContinue" class="send" type="button" :disabled="busy || !thread.controls.canContinue" aria-label="继续" title="继续"
          @click="thread.send({ type: 'continue' })">
          <Play :size="16" fill="currentColor" />
        </button>
        <button v-else class="send" type="submit" :disabled="!ready" aria-label="发送" :title="sending ? '正在发送' : waitingHint || '发送'">
          <el-icon v-if="sending" class="is-loading" :size="18"><LoaderCircle /></el-icon>
          <ArrowUp v-else :size="19" />
        </button>
      </div>
    </form>
    <ReferencePicker v-if="picking" :kind="picking"
      @select="editor?.insert($event)" @close="picking = undefined; editor?.endPick(); editor?.focus()" />
  </div>
</template>

<style scoped>
.composer { position: relative; width: min(100% - 40px, 760px); margin: 0 auto 22px; }
.status { margin: 0 4px 6px; }
form { cursor: text; border-radius: 25px; padding: 7px; border: 1px solid var(--color-border-ink); box-shadow: var(--shadow-sm); }
form:focus-within { border-color: var(--color-brand-light-5); box-shadow: 0 0 0 1px var(--color-brand-glow), var(--shadow-sm); }
.entry { position: relative; display: grid; grid-template-columns: auto auto minmax(0, 1fr) 34px; align-items: center; column-gap: 10px; }
.entry .tools { grid-area: 2 / 1; border-radius: var(--radius-pill); }
.tools[aria-expanded="true"] { background: var(--color-surface-muted); }
.entry .mode { grid-area: 2 / 2; }
.entry small { grid-area: 2 / 3; justify-self: end; }
.entry .send { grid-area: 2 / 4; }
.entry .editor { grid-area: 2 / 3; }
.expanded .editor { grid-area: 1 / 1 / 2 / -1; width: calc(100% - 20px); margin: 10px 10px 18px; }
.measure, .entry :deep(.tiptap) {
  font: inherit;
  font-size: 1rem;
  line-height: 1.5;
  padding: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.entry :deep(.tiptap) { outline: none; max-height: min(6lh, 30dvh); overflow-y: auto; }
.expanded :deep(.tiptap) { min-height: 2lh; }
.measure { grid-area: 2 / 3 / 3 / 4; position: absolute; inset: 0 0 auto; visibility: hidden; max-height: 2lh; overflow: hidden; }
.measure::before { content: attr(data-text) '\200b'; }
button { display: inline-flex; align-items: center; justify-content: center; background: transparent; border: 0; padding: 6px; color: inherit; border-radius: var(--radius-control); }
button:hover:not(:disabled) { color: var(--color-brand); background: var(--color-brand-soft); }
button:disabled { opacity: .55; }
.send { background: var(--color-brand); color: var(--color-text-on-primary); width: 34px; height: 34px; border-radius: var(--radius-pill); padding: 0; }
.send:hover:not(:disabled) { background: var(--color-brand-hover); color: var(--color-text-on-primary); }
.pictures { display: flex; gap: 10px; padding: 4px 4px 14px; overflow-x: auto; }
.pictures > div { flex: none; position: relative; }
.pictures .el-image {
  display: block;
  width: min(122px, 16.5dvh, 26vw);
  aspect-ratio: 1;
  border-radius: 14px;
  background: var(--color-surface-subtle);
  border: var(--card-border);
}
@media (hover: hover) {
  .pictures > div:not(:hover, :focus-within) button { opacity: 0; }
}
.pictures button { position: absolute; top: 5px; right: 5px; background: var(--color-surface); border-radius: var(--radius-pill); padding: 4px; box-shadow: var(--shadow-sm); }
@media (max-height: 630px), (max-width: 780px) {
  .pictures { padding-bottom: 6px; }
  .expanded .editor { margin-block: 8px 10px; }
}
@media (max-width: 780px) {
  .entry { column-gap: 6px; }
  .composer { width: calc(100% - 24px); margin-bottom: max(12px, env(safe-area-inset-bottom)); }
}
</style>
