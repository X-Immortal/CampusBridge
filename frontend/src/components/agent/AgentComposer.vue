<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowUp, ImagePlus, Link2, Square, X, Play } from '@lucide/vue'
import type { Conversation, Picture } from '@/composables/agent/thread'
import { useAgentDrafts } from '@/stores/agentDrafts'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import ReferencePicker from './ReferencePicker.vue'
import AgentReferences from './AgentReferences.vue'

const props = defineProps<{ thread?: Conversation; creating: boolean }>()
const drafts = useAgentDrafts()
const draft = computed(() => drafts.draft(props.thread?.view.id ?? ''))
const emit = defineEmits<{ send: [] }>()
const fileInput = ref<HTMLInputElement>()
const picking = ref(false)
const reading = ref(false)
const running = computed(() => props.thread?.log.state === 'running')
const waiting = computed(() => props.thread?.log.state === 'waiting')
const viewer = computed(() => running.value && !props.thread?.log.initiator)
const busy = computed(() => props.creating || props.thread?.view.busy || props.thread?.view.stopping || reading.value)
const disabled = computed(() => !!busy.value || viewer.value || waiting.value || !!props.thread?.view.error || (!!props.thread && !props.thread.view.loaded))
const hasMessage = computed(() => !!draft.value.text.trim() || !!draft.value.pictures.length)
const ready = computed(() => !disabled.value && hasMessage.value)
const showStop = computed(() => props.thread?.view.stopping || waiting.value || (running.value && !viewer.value && !hasMessage.value))
const stopLabel = computed(() => waiting.value ? '停止全部等待' : '停止')
const showContinue = computed(() => props.thread?.view.canContinue && !hasMessage.value && !draft.value.references.length)
const placeholder = computed(() => {
  if (viewer.value) return '助手正在其他窗口执行，你可以在这里查看进度'
  if (waiting.value) return '请先答复上方的问题或确认操作'
  return running.value ? '补充要求…' : '输入你的问题，或添加图片…'
})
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
  if (!files.length || disabled.value) return
  const error = files.map(imageError).find(Boolean)
  if (error) return notify('warning', error)
  const target = draft.value
  reading.value = true
  try { target.pictures.push(...await Promise.all(files.map(read))) }
  catch { notify('error', '图片读取失败，请重新选择') }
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
    void attach(images)
  }
}

function enter(event: Event | KeyboardEvent) {
  if (!(event instanceof KeyboardEvent)) return
  if (event.isComposing || event.shiftKey || event.key !== 'Enter') return
  event.preventDefault()
  if (ready.value) emit('send')
}
</script>

<template>
  <div class="composer">
    <form @submit.prevent="ready && emit('send')">
      <AgentReferences v-if="draft.references.length" :items="draft.references" :removable="!disabled" @remove="draft.references.splice($event, 1)" />
      <div v-if="sources.length" class="pictures">
        <div v-for="(src, index) of sources" :key="index">
          <el-image :src="src" :preview-src-list="sources" :initial-index="index" preview-teleported fit="cover" alt="待发送图片" />
          <button type="button" :aria-label="'移除图片 ' + (index + 1)" :disabled="disabled" @click="draft.pictures.splice(index, 1)"><X :size="14" /></button>
        </div>
      </div>
      <el-input v-model="draft.text" type="textarea" resize="none" :autosize="{ minRows: 2, maxRows: 6 }"
        aria-label="给校园助手发消息" :placeholder="placeholder" :disabled="disabled" maxlength="8000" @keydown="enter" @paste="paste" />
      <div class="tools">
        <input ref="fileInput" type="file" multiple hidden :accept="imageAccept" @change="choose" />
        <button type="button" aria-label="添加图片" title="添加图片" :disabled="disabled" @click="fileInput?.click()"><ImagePlus :size="20" /></button>
        <button type="button" aria-label="添加引用" title="添加引用" :disabled="disabled" @click="picking = true"><Link2 :size="20" /></button>
        <span v-if="thread?.view.stopping" role="status">正在停止…</span>
        <span v-else-if="thread?.view.error" role="status">等待重新加载</span>
        <span v-else-if="waiting" role="status">等待答复或确认</span>
        <span v-else-if="running" role="status">{{ viewer ? '其他窗口正在执行' : '助手正在处理…' }}</span>
        <small v-if="draft.text.length > 7500">{{ draft.text.length }} / 8000</small>
        <button v-if="thread && showStop" class="send" type="button" :disabled="busy || !!thread.view.error" :aria-label="stopLabel" :title="stopLabel" @click="thread.stop()">
          <Square :size="14" fill="currentColor" />
        </button>
        <button v-else-if="thread && showContinue" class="send" type="button" :disabled="disabled" aria-label="继续" title="继续"
          @click="thread.send({ type: 'continue' })">
          <Play :size="16" fill="currentColor" />
        </button>
        <button v-else class="send" type="submit" :disabled="!ready" aria-label="发送" title="发送">
          <ArrowUp :size="19" />
        </button>
      </div>
    </form>
    <ReferencePicker v-if="picking" v-model="picking" :references="draft.references" :disabled="disabled" @select="drafts.attach" />
  </div>
</template>

<style scoped>
.composer { width: min(100% - 40px, 760px); margin: 0 auto 22px; }
.tools, .pictures { display: flex; align-items: center; gap: 12px; color: var(--color-text-muted); font-size: var(--font-size-sm); }
.tools span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tools small, .tools button { flex: none; }
form { border-radius: var(--radius-modal); padding: 12px 14px 10px; border: 1px solid var(--color-border-ink); box-shadow: var(--shadow-sm); }
form:focus-within { border-color: var(--color-brand-light-5); box-shadow: 0 0 0 3px var(--color-brand-glow); }
form :deep(.el-textarea__inner) { padding: 2px; box-shadow: none; font-size: var(--font-size-base); line-height: 1.6; background: transparent; }
.tools { margin-top: 4px; }
button { display: inline-flex; align-items: center; justify-content: center; background: transparent; border: 0; padding: 6px; color: inherit; border-radius: var(--radius-control); }
button:hover:not(:disabled) { color: var(--color-brand); background: var(--color-brand-soft); }
button:disabled { opacity: .55; }
.send { margin-left: auto; background: var(--color-brand); color: var(--color-text-on-primary); width: 34px; height: 34px; border-radius: var(--radius-pill); padding: 0; }
.send:hover:not(:disabled) { background: var(--color-brand-hover); color: var(--color-text-on-primary); }
.pictures { overflow: auto; padding: 6px; }
.pictures div { flex: none; position: relative; }
.pictures .el-image { width: 56px; height: 56px; border-radius: var(--radius-control); }
.pictures button { position: absolute; top: -5px; right: -5px; background: var(--color-surface); padding: 3px; box-shadow: var(--shadow-sm); }
@media (max-width: 780px) {
  .composer { width: calc(100% - 24px); margin-bottom: max(12px, env(safe-area-inset-bottom)); }
}
</style>
