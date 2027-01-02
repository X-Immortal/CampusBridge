<script setup lang="ts">
import { computed, ref, toRef } from 'vue'
import { ClickOutside as vClickOutside } from 'element-plus'
import { ArrowUp, LoaderCircle, Play, Plus, Square } from '@lucide/vue'
import { createDraftClipboard } from '@/composables/draftClipboard'
import { useComposerWrap } from '@/composables/useComposerWrap'
import { useReferenceMenu } from '@/composables/useReferenceMenu'
import type { Picture } from '@/composables/agent/input'
import type { Conversation } from '@/composables/agent/thread'
import type { Draft } from '@/stores/agentDrafts'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import ReferencePicker from '@/components/references/ReferencePicker.vue'
import ReferenceMenu from '@/components/references/ReferenceMenu.vue'
import AgentPictures from './AgentPictures.vue'
import AgentApprovalMode from './AgentApprovalMode.vue'
import ReferenceEditor from '@/components/references/ReferenceEditor.vue'

const props = defineProps<{ thread?: Conversation; draft: Draft; creating: boolean }>()
const draft = toRef(props, 'draft')
const emit = defineEmits<{ send: [confirmImportantActions: boolean] }>()
const initialMode = ref(true)
const confirmImportantActions = computed(() => props.thread ? props.thread.view.confirmImportantActions : initialMode.value)

function changeMode(confirm: boolean) {
  if (props.thread) void props.thread.changeMode(confirm)
  else initialMode.value = confirm
}
const fileInput = ref<HTMLInputElement>()
const { editor, adding, picking, menuOpen, closeMenu, pick, closePicker, menuKey } = useReferenceMenu()

const running = computed(() => props.thread?.log.state === 'running')
const waiting = computed(() => props.thread?.log.state === 'waiting')
const viewer = computed(() => props.thread?.controls.viewer)
const sending = computed(() => props.creating || props.thread?.view.busy)
const busy = computed(() => !!draft.value.pendingPictures || props.creating)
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
const wrapped = useComposerWrap()
const expanded = computed(() => wrapped.value || !!draft.value.pictures.length || draft.value.text.includes('](cb://'))

const clipboard = createDraftClipboard<Picture>()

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

function addPictures(items: File[] | Picture[]) {
  const target = draft.value
  const pending = (target.pendingPictures ?? Promise.resolve()).then(async () => {
    try {
      const pictures = await Promise.all(items.map(item => item instanceof File ? read(item) : item))
      target.pictures.push(...pictures)
    } catch { notify('error', '图片读取失败，请重新选择') }
    finally {
      if (target.pendingPictures === pending) target.pendingPictures = undefined
    }
  })
  target.pendingPictures = pending
  editor.value?.focus()
}

function attach(input: FileList | null) {
  if (!input?.length) return
  const files = Array.from(input)
  const error = files.map(imageError).find(Boolean)
  if (error) return notify('warning', error)
  addPictures(files)
}

function choose(event: Event) {
  const input = event.target as HTMLInputElement
  attach(input.files)
  input.value = ''
}

function copyPicture(event: ClipboardEvent, index: number) {
  const pictures = draft.value.pictures
  if (clipboard.write(event, pictures[index], '[图片]') && event.type === 'cut') {
    pictures.splice(index, 1)
    editor.value?.focus()
  }
}

function paste(event: ClipboardEvent) {
  const picture = clipboard.read(event)
  const files = event.clipboardData?.files
  if (!picture && !files?.length) return
  event.preventDefault()
  event.stopPropagation()
  if (picture) addPictures([picture])
  else if (files) attach(files)
}

defineExpose({ attach })

function submit() {
  if (!ready.value) return
  closeMenu()
  editor.value?.focus()
  emit('send', confirmImportantActions.value)
}
</script>

<template>
  <div v-click-outside="closeMenu" class="composer">
    <ReferenceMenu v-if="menuOpen" ref="menu" :suggestion="editor?.suggestion" allow-image @pick="pick"
      @image="closeMenu(); fileInput?.click()" @select="editor?.insert([$event]); editor?.focus()" />
    <form @submit.prevent="submit" @click.self="editor?.focus()" @paste.capture="paste">
      <AgentPictures v-if="draft.pictures.length" v-model="draft.pictures" @copy="copyPicture" @focus-editor="editor?.focus()" />
      <div class="entry" :class="{ expanded }" @click.self="editor?.focus()">
        <input ref="fileInput" type="file" multiple hidden :accept="imageAccept" @change="choose" />
        <button type="button" class="tools" aria-label="添加内容" data-tip="添加内容" aria-haspopup="menu" :aria-expanded="menuOpen"
          @keydown="menuKey" @click="menuOpen ? closeMenu() : adding = true"><Plus :size="22" /></button>
        <span ref="measure" class="measure" aria-hidden="true" :data-text="draft.text || placeholder" />
        <ReferenceEditor ref="editor" label="给校园助手发消息" v-model="draft.text" class="editor" @submit="submit" @keydown.capture="menuKey" @focusin="adding = false"
          :placeholder="placeholder" />
        <small v-if="draft.text.length > 7500" class="muted">{{ draft.text.length }} / 8000</small>
        <AgentApprovalMode class="mode" :confirm="confirmImportantActions"
          :disabled="!canSend" @open="closeMenu" @change="changeMode" />
        <button v-if="thread && showStop" class="send" type="button" :disabled="busy || !thread.controls.canStop" :aria-label="stopLabel" :data-tip="stopLabel" @click="thread.stop()">
          <el-icon v-if="thread.view.stopping || sending" class="is-loading" :size="18"><LoaderCircle /></el-icon>
          <Square v-else :size="14" fill="currentColor" />
        </button>
        <button v-else-if="thread && showContinue" class="send" type="button" :disabled="busy || !thread.controls.canContinue" aria-label="继续" data-tip="继续"
          @click="thread.send({ type: 'continue' })">
          <el-icon v-if="sending" class="is-loading" :size="18"><LoaderCircle /></el-icon>
          <Play v-else :size="16" fill="currentColor" />
        </button>
        <button v-else class="send" type="submit" :disabled="!ready" aria-label="发送" :data-tip="sending ? '正在发送' : waitingHint || '发送'">
          <el-icon v-if="sending" class="is-loading" :size="18"><LoaderCircle /></el-icon>
          <ArrowUp v-else :size="19" />
        </button>
      </div>
    </form>
    <ReferencePicker v-if="picking" :kind="picking"
      @select="editor?.insert($event)" @close="closePicker" />
  </div>
</template>

<style scoped>
.composer { position: relative; width: min(100% - 40px, 760px); margin: 0 auto 22px; }
form { cursor: text; border-radius: 25px; padding: 7px; border: 1px solid var(--color-border-ink); box-shadow: var(--shadow-sm); }
form:focus-within { border-color: var(--color-brand-light-5); box-shadow: 0 0 0 1px var(--color-brand-glow), var(--shadow-sm); }
.entry { position: relative; display: grid; grid-template-columns: auto minmax(0, 1fr) auto 34px; align-items: center; column-gap: 10px; }
.entry .tools { grid-area: 2 / 1; border-radius: var(--radius-pill); }
.tools[aria-expanded="true"] { background: var(--color-surface-muted); }
.entry .mode { grid-area: 2 / 3; }
.entry small { grid-area: 2 / 2; justify-self: end; }
.entry .send { grid-area: 2 / 4; }
.entry .editor { grid-area: 2 / 2; }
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
.measure { grid-area: 2 / 2 / 3 / 3; position: absolute; inset: 0 0 auto; visibility: hidden; max-height: 2lh; overflow: hidden; }
.measure::before { content: attr(data-text) '\200b'; }
button { display: inline-flex; align-items: center; justify-content: center; background: transparent; border: 0; padding: 6px; color: inherit; border-radius: var(--radius-control); }
button:hover:not(:disabled) { color: var(--color-brand); background: var(--color-brand-soft); }
button:disabled { opacity: .55; }
.send { background: var(--color-brand); color: var(--color-text-on-primary); width: 34px; height: 34px; border-radius: var(--radius-pill); padding: 0; }
.send:hover:not(:disabled) { background: var(--color-brand-hover); color: var(--color-text-on-primary); }
@media (max-height: 630px), (max-width: 780px) {
  .expanded .editor { margin-block: 8px 10px; }
}
@media (max-width: 780px) {
  .entry { column-gap: 6px; }
  .composer { width: calc(100% - 24px); margin-bottom: max(12px, env(safe-area-inset-bottom)); }
}
</style>
