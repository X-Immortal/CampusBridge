<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Image as ImageIcon, X } from '@lucide/vue'
import { sendImageMessage, sendMessage } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { useChatDraftsStore } from '@/stores/chatDrafts'

const props = defineProps<{
  conversationId: number
  context?: Schema<'MessageContext'>
  contextTitle?: string | null
  blocked: boolean
}>()
const emit = defineEmits<{ sent: [message: Schema<'MessageView'>]; typing: [value: string]; clearContext: [] }>()
const drafts = useChatDraftsStore()
const text = computed({
  get: () => drafts.texts[props.conversationId] ?? '',
  set: value => { drafts.texts[props.conversationId] = value }
})
const picker = ref<HTMLInputElement>()
const editor = ref<HTMLTextAreaElement>()
const image = shallowRef<File>()
const preview = ref('')
const { busy, run } = useAction()
const canSend = computed(() => !busy.value && !props.blocked && (!!image.value || !!text.value.trim()))

watch(image, (file, _, cleanup) => {
  preview.value = file ? URL.createObjectURL(file) : ''
  const url = preview.value
  if (url) cleanup(() => URL.revokeObjectURL(url))
})

function selectImage(files?: FileList | null) {
  if (!files?.length || busy.value) return
  if (files.length !== 1 || image.value) {
    ElMessage.warning('每次可发送一张图片')
    return
  }
  const file = files[0]
  if (!['image/png', 'image/jpeg', 'image/webp'].includes(file.type) || file.size > 5 * 1024 * 1024) {
    ElMessage.warning('请选择不超过 5 MB 的 PNG、JPEG 或 WebP 图片')
    return
  }
  image.value = file
  editor.value?.focus()
}

function pickImage() {
  selectImage(picker.value?.files)
  if (picker.value) picker.value.value = ''
}

function paste(event: ClipboardEvent) {
  if (!event.clipboardData?.files.length) return
  event.preventDefault()
  selectImage(event.clipboardData.files)
}

const expanded = ref(false)
function resize() {
  const area = editor.value
  if (!area) return
  if (!text.value) expanded.value = false
  area.style.height = 'auto'
  area.style.height = area.scrollHeight + 'px'
  if (!expanded.value && area.scrollHeight > parseFloat(getComputedStyle(area).lineHeight)) {
    expanded.value = true
    void nextTick(resize)
  }
}
watch([text, editor], resize, { flush: 'post' })

useUnsavedChanges(() => !!image.value, () => busy.value, { preserveOnQueryChange: true })
function beforeUnload(event: BeforeUnloadEvent) {
  if (text.value.trim()) { event.preventDefault(); event.returnValue = '' }
}
onMounted(() => {
  window.addEventListener('beforeunload', beforeUnload)
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', beforeUnload)
  window.removeEventListener('resize', resize)
})

async function send() {
  if (!canSend.value) return
  const content = text.value
  const file = image.value
  const context = props.contextTitle === null ? undefined : props.context
  const ok = await run(async () => {
    if (file) {
      emit('sent', await sendImageMessage(props.conversationId, file, context))
      image.value = undefined
    }
    if (content.trim()) {
      emit('sent', await sendMessage(props.conversationId, { content: content.trim(), context: file ? undefined : context }))
      if (text.value === content) {
        text.value = ''
        emit('typing', '')
      }
    }
  })
  if (ok && props.context) emit('clearContext')
  if (!window.matchMedia('(pointer: coarse)').matches) editor.value?.focus()
}

function keydown(event: KeyboardEvent) {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing || event.keyCode === 229) return
  if (window.matchMedia('(pointer: coarse)').matches && !event.ctrlKey && !event.metaKey) return
  event.preventDefault()
  if (!event.repeat) void send()
}
</script>

<template>
  <el-alert v-if="blocked" type="warning" title="你已将对方拉黑，解除拉黑后可继续沟通" :closable="false" />
  <form v-else class="composer" :class="{ expanded }" @submit.prevent="send"
    @dragover.prevent @drop.prevent="selectImage($event.dataTransfer?.files)" @paste="paste">
    <div v-if="context" class="draft-context">
      <span v-if="contextTitle === null">{{ context.type === 'POST' ? '这篇帖子' : '这项任务' }}暂时无法引用，只会发送你的消息。</span>
      <span v-else>{{ contextTitle || (context.type === 'POST' ? '引用帖子' : '引用任务') }}</span>
      <button type="button" :disabled="busy" aria-label="取消引用" @click="emit('clearContext')"><X :size="15" /></button>
    </div>
    <div v-if="preview" class="attachment">
      <img :src="preview" alt="待发送图片" />
      <button type="button" :disabled="busy" aria-label="移除图片" @click="image = undefined"><X :size="15" /></button>
    </div>
    <input ref="picker" type="file" accept="image/png,image/jpeg,image/webp" hidden @change="pickImage" />
    <button class="pick-image" type="button" :disabled="busy || !!image" aria-label="选择图片" title="选择图片，也可粘贴或拖入"
      @click="picker?.click()"><ImageIcon :size="21" :stroke-width="1.8" /></button>
    <textarea ref="editor" v-model="text" aria-label="私信消息" placeholder="发消息…" rows="1" maxlength="2000"
      @keydown="keydown" @input="emit('typing', text)" />
    <span v-if="expanded" class="hint">按 Enter 发送，Shift + Enter 换行</span>
    <button class="send" type="submit" :disabled="!canSend">{{ busy ? '发送中' : '发送' }}</button>
  </form>
</template>

<style scoped>
.composer {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 10px 12px;
  min-height: 73px;
  padding: 14px 21px;
  max-height: 48dvh;
  overflow-y: auto;
}
button { display: grid; place-items: center; background: none; color: var(--color-text-muted); border: 0; padding: 0; }
button:not(:disabled):hover { color: var(--color-brand); }
.pick-image { width: 32px; height: 34px; margin-left: -5px; }
.pick-image:disabled { opacity: .5; }
textarea {
  width: 100%;
  resize: none;
  padding: 0 0 0 17px;
  height: 24px;
  max-height: min(120px, 22dvh);
  border: 0;
  border-left: 1px solid var(--color-border);
  outline: 0;
  background: transparent;
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 24px;
  overflow-wrap: anywhere;
}
textarea::placeholder { color: #808395; }
.composer:focus-within { box-shadow: 0 -1px var(--color-brand-border); }
.expanded textarea { grid-column: 1 / -1; order: -1; padding: 0; border: 0; }
.hint { justify-self: end; color: var(--color-text-muted); font-size: var(--font-size-xs); }
.send {
  grid-column: 3;
  height: 35px;
  padding: 0 22px;
  color: white;
  background: var(--color-brand);
  font-size: .875rem;
  border-radius: 9px;
}
.send:not(:disabled):hover { background: var(--color-brand-hover); color: white; }
.send:disabled { opacity: .78; }
.draft-context, .attachment { grid-column: 1 / -1; order: -2; }
.draft-context {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: .8125rem;
  color: var(--color-brand);
}
.draft-context span { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.draft-context button { padding: 4px; }
.attachment { position: relative; width: fit-content; }
.attachment img { display: block; height: 64px; max-width: 110px; object-fit: contain; border-radius: 6px; }
.attachment button {
  position: absolute;
  top: -6px;
  right: -8px;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--color-surface);
  box-shadow: var(--shadow-sm);
}
@media (max-width: 780px), (pointer: coarse) {
  .hint { display: none; }
}
@media (max-width: 780px) {
  .composer { padding: 12px 16px max(12px, env(safe-area-inset-bottom)); min-height: 65px; }
  textarea { border: none; padding: 0; font-size: 16px; }
  .send { padding-inline: 16px; }
}
</style>
