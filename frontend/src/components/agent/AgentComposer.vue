<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, toRef } from 'vue'
import type { InputInstance } from 'element-plus'
import { ArrowUp, Plus, ImagePlus, Link2, LoaderCircle, Square, X, Play } from '@lucide/vue'
import type { Conversation, Picture } from '@/composables/agent/thread'
import { useAgentDrafts, type Draft } from '@/stores/agentDrafts'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import ReferencePicker from './ReferencePicker.vue'
import AgentReferences from './AgentReferences.vue'

const props = defineProps<{ thread?: Conversation; draft: Draft; creating: boolean }>()
const drafts = useAgentDrafts()
const draft = toRef(props, 'draft')
const textarea = ref<InputInstance>()
const emit = defineEmits<{ send: [] }>()
const fileInput = ref<HTMLInputElement>()
const picking = ref(false)
const reading = ref(false)
const running = computed(() => props.thread?.log.state === 'running')
const waiting = computed(() => props.thread?.log.state === 'waiting')
const viewer = computed(() => running.value && !props.thread?.log.initiator)
const sending = computed(() => props.creating || props.thread?.view.busy)
const busy = computed(() => sending.value || props.thread?.view.stopping || reading.value)
const blocked = computed(() => busy.value || viewer.value || waiting.value || !!props.thread?.view.error ||
  (!!props.thread && !props.thread.view.loaded))
const hasMessage = computed(() => !!draft.value.text.trim() || !!draft.value.pictures.length)
const ready = computed(() => !blocked.value && hasMessage.value && draft.value.text.length <= 8000)
const showStop = computed(() => props.thread?.view.stopping || waiting.value || (running.value && !viewer.value && !hasMessage.value))
const stopLabel = computed(() => waiting.value ? '停止全部等待' : '停止')
const showContinue = computed(() => props.thread?.view.canContinue && !hasMessage.value && !draft.value.references.length)
const expanded = ref(false)
const measure = ref<HTMLElement>()
// Measure against the compact row even when the editor spans the full width.
const observer = new ResizeObserver(([entry]) => {
  expanded.value = entry.contentRect.height > Math.ceil(parseFloat(getComputedStyle(entry.target).lineHeight))
  void nextTick(() => textarea.value?.resizeTextarea())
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

function submit() {
  if (!ready.value) return
  textarea.value?.focus()
  emit('send')
}

function enter(event: Event | KeyboardEvent) {
  if (!(event instanceof KeyboardEvent)) return
  if (event.isComposing || event.keyCode === 229 || event.shiftKey || event.key !== 'Enter') return
  event.preventDefault()
  if (!event.repeat) submit()
}
</script>

<template>
  <div class="composer">
    <div v-if="thread?.view.stopping || thread?.view.error || waiting || viewer" class="status muted" role="status">
      <span v-if="thread?.view.stopping">正在停止…</span>
      <span v-else-if="thread?.view.error">等待重新加载</span>
      <span v-else-if="waiting">等待答复或确认</span>
      <span v-else>其他窗口正在执行</span>
    </div>
    <form @submit.prevent="submit">
      <AgentReferences v-if="draft.references.length" :items="draft.references" removable @remove="draft.references.splice($event, 1)" />
      <div v-if="sources.length" class="pictures">
        <div v-for="(src, index) of sources" :key="index">
          <el-image :src="src" :preview-src-list="sources" :initial-index="index" preview-teleported fit="cover" alt="待发送图片" />
          <button type="button" :aria-label="'移除图片 ' + (index + 1)" @click="draft.pictures.splice(index, 1)"><X :size="14" /></button>
        </div>
      </div>
      <div class="entry" :class="{ expanded }">
        <input ref="fileInput" type="file" multiple hidden :accept="imageAccept" @change="choose" />
        <el-dropdown class="tools" trigger="click" placement="top-start">
          <button type="button" aria-label="添加图片或引用" title="添加图片或引用"><Plus :size="22" /></button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item :icon="ImagePlus" :disabled="reading" @click="fileInput?.click()">添加图片</el-dropdown-item>
              <el-dropdown-item :icon="Link2" @click="picking = true">添加引用</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <span ref="measure" class="measure" aria-hidden="true" :data-text="draft.text" />
        <el-input ref="textarea" v-model="draft.text" type="textarea" resize="none" :autosize="{ minRows: 1, maxRows: 6 }"
          aria-label="给校园助手发消息" :placeholder="running && !viewer ? '补充要求…' : '输入你的问题…'"
          maxlength="8000" @keydown="enter" @paste="paste" />
        <small v-if="draft.text.length > 7500" class="muted">{{ draft.text.length }} / 8000</small>
        <button v-if="thread && showStop" class="send" type="button" :disabled="busy || !!thread.view.error" :aria-label="stopLabel" :title="stopLabel" @click="thread.stop()">
          <Square :size="14" fill="currentColor" />
        </button>
        <button v-else-if="thread && showContinue" class="send" type="button" :disabled="blocked" aria-label="继续" title="继续"
          @click="thread.send({ type: 'continue' })">
          <Play :size="16" fill="currentColor" />
        </button>
        <button v-else class="send" type="submit" :disabled="!ready" aria-label="发送" :title="sending ? '正在发送' : '发送'">
          <el-icon v-if="sending" class="is-loading" :size="18"><LoaderCircle /></el-icon>
          <ArrowUp v-else :size="19" />
        </button>
      </div>
    </form>
    <ReferencePicker v-if="picking" v-model="picking" :references="draft.references" @select="drafts.attach" />
  </div>
</template>

<style scoped>
.composer { width: min(100% - 40px, 760px); margin: 0 auto 22px; }
.status { margin: 0 4px 6px; }
.pictures { display: flex; align-items: center; gap: 6px; color: var(--color-text-muted); }
form { border-radius: var(--radius-modal); padding: 10px 12px; border: 1px solid var(--color-border-ink); box-shadow: var(--shadow-sm); }
form:focus-within { border-color: var(--color-brand-light-5); box-shadow: 0 0 0 3px var(--color-brand-glow); }
.entry { position: relative; display: grid; grid-template-columns: auto minmax(0, 1fr) 34px; align-items: center; column-gap: 10px; }
.tools { grid-area: 2 / 1; color: var(--color-text); }
.tools button { border-radius: var(--radius-pill); }
.entry small { grid-area: 2 / 2; justify-self: end; }
.entry .send { grid-area: 2 / 3; }
.entry :deep(.el-textarea) { grid-area: 2 / 2; }
.expanded :deep(.el-textarea) { grid-area: 1 / 1 / 2 / -1; margin: 3px 0 8px; }
.measure, .entry :deep(.el-textarea__inner) {
  font: inherit;
  font-size: var(--font-size-base);
  line-height: 1.5;
  padding: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.entry :deep(.el-textarea__inner) { box-shadow: none; background: transparent; max-height: min(6lh, 30dvh); overflow-y: auto; }
.measure { grid-area: 2 / 2; position: absolute; inset: 0 0 auto; visibility: hidden; max-height: 2lh; overflow: hidden; }
.measure::before { content: attr(data-text) '\200b'; }
button { display: inline-flex; align-items: center; justify-content: center; background: transparent; border: 0; padding: 6px; color: inherit; border-radius: var(--radius-control); }
button:hover:not(:disabled) { color: var(--color-brand); background: var(--color-brand-soft); }
button:disabled { opacity: .55; }
.send { background: var(--color-brand); color: var(--color-text-on-primary); width: 34px; height: 34px; border-radius: var(--radius-pill); padding: 0; }
.send:hover:not(:disabled) { background: var(--color-brand-hover); color: var(--color-text-on-primary); }
.pictures { overflow: auto; padding: 6px; }
.pictures div { flex: none; position: relative; }
.pictures .el-image { width: 56px; height: 56px; border-radius: var(--radius-control); }
.pictures button { position: absolute; top: -5px; right: -5px; background: var(--color-surface); padding: 3px; box-shadow: var(--shadow-sm); }
@media (max-width: 780px) {
  .entry { column-gap: 6px; }
  .composer { width: calc(100% - 24px); margin-bottom: max(12px, env(safe-area-inset-bottom)); }
}
</style>
