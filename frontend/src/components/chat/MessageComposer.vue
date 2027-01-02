<script setup lang="ts">
import StatusBanner from '@/components/shared/StatusBanner.vue'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { computed, nextTick, ref, shallowRef, watch } from 'vue'
import { useFilePreviews } from '@/composables/useFilePreviews'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import { Image as ImageIcon, X } from '@lucide/vue'
import { sendImageMessage, sendMessage } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useBeforeUnload, useUnsavedChanges } from '@/composables/useUnsavedChanges'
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
const previews = useFilePreviews(() => image.value ? [image.value] : [])
const { busy, run } = useAction()
const canSend = computed(() => !busy.value && !props.blocked && (!!image.value || !!text.value.trim()))

function selectImage(files?: FileList | null) {
  if (!files?.length || busy.value) return
  if (files.length !== 1 || image.value) {
    notify('warning', '每次可发送一张图片')
    return
  }
  const file = files[0]
  const error = imageError(file)
  if (error) return notify('warning', error)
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
const measure = ref<HTMLElement>()
// 展开后的输入框占满整行，收起条件始终按两侧按钮之间的宽度判断。
watch(measure, (element, _, cleanup) => {
  if (!element) return
  const observer = new ResizeObserver(([entry]) => {
    expanded.value = entry.contentRect.height > parseFloat(getComputedStyle(element).lineHeight)
    void nextTick(resize)
  })
  observer.observe(element)
  cleanup(() => observer.disconnect())
})

function resize() {
  const area = editor.value
  if (!area) return
  area.style.height = 'auto'
  area.style.height = area.scrollHeight + 'px'
}
watch([text, editor], resize, { flush: 'post' })

useUnsavedChanges(() => !!image.value, () => busy.value, { preserveOnQueryChange: true })
useBeforeUnload(() => !!text.value.trim())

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
  <StatusBanner v-if="blocked" tone="warning" text="你已将对方拉黑，解除拉黑后可继续沟通" />
  <form v-else class="composer" :class="{ expanded }" @submit.prevent="send"
    @dragover.prevent @drop.prevent="selectImage($event.dataTransfer?.files)" @paste="paste">
    <div v-if="context" class="draft-context">
      <ActionWarning v-if="contextTitle === null">{{ context.type === 'POST' ? '帖子' : '任务' }}暂时无法引用，只会发送你的消息。</ActionWarning>
      <span v-else class="quote-title">{{ contextTitle || (context.type === 'POST' ? '引用帖子' : '引用任务') }}</span>
      <button type="button" :disabled="busy" aria-label="取消引用" data-tip="取消引用" @click="emit('clearContext')"><X :size="15" /></button>
    </div>
    <div v-if="image" class="attachment">
      <img :src="previews[0]" alt="待发送图片" />
      <button type="button" :disabled="busy" aria-label="移除图片" data-tip="移除图片" @click="image = undefined"><X :size="15" /></button>
    </div>
    <input ref="picker" type="file" :accept="imageAccept" hidden @change="pickImage" />
    <button class="pick-image" type="button" :disabled="busy || !!image" aria-label="选择图片" data-tip="选择图片，也可粘贴或拖入"
      @click="picker?.click()"><ImageIcon :size="21" :stroke-width="1.8" /></button>
    <span ref="measure" class="measure" aria-hidden="true" :data-text="text" />
    <textarea ref="editor" v-model="text" aria-label="私信消息" placeholder="发消息…" rows="1" maxlength="2000"
      @keydown="keydown" @input="emit('typing', text)" />
    <button class="send" type="submit" :disabled="!canSend" data-tip="Enter 发送，Shift + Enter 换行">{{ busy ? '发送中' : '发送' }}</button>
  </form>
</template>

<style scoped>
.composer {
  position: relative;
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
button:not(.send):enabled:is(:hover, :focus-visible) { color: var(--color-brand); background: var(--color-brand-soft); }
.pick-image, .draft-context button { border-radius: var(--radius-control); }
.pick-image { width: 32px; height: 34px; margin-left: -5px; }
.pick-image:disabled { opacity: .5; }
textarea, .measure {
  width: 100%;
  padding: 0 0 0 17px;
  border: 0;
  border-left: 1px solid var(--color-border);
  outline: 0;
  background: transparent;
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 24px;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
.measure { position: absolute; grid-column: 2 / 3; top: 0; visibility: hidden; max-height: 2lh; overflow: hidden; }
.measure::before { content: attr(data-text) '\200b'; }
textarea { resize: none; height: 24px; max-height: min(120px, 22dvh); }
textarea::placeholder { color: #808395; }
.composer:focus-within { box-shadow: 0 -1px var(--color-brand-border); }
.expanded textarea { grid-column: 1 / -1; order: -1; padding: 0; border: 0; }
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
.draft-context > .quote-title { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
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
@media (max-width: 780px) {
  .composer { padding: 12px 16px max(12px, env(safe-area-inset-bottom)); min-height: 65px; }
  textarea, .measure { border: none; padding: 0; font-size: 16px; }
  .send { padding-inline: 16px; }
}
</style>
