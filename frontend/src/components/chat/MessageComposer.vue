<script setup lang="ts">
import { ClickOutside as vClickOutside } from 'element-plus'
import ReferenceEditor from '@/components/references/ReferenceEditor.vue'
import ReferenceMenu from '@/components/references/ReferenceMenu.vue'
import ReferencePicker from '@/components/references/ReferencePicker.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'
import { useReferenceMenu } from '@/composables/useReferenceMenu'
import { namedReference, type Reference } from '@/composables/references'
import { sourceReference } from '@/composables/useChatTitles'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { computed, ref, shallowRef, watch } from 'vue'
import { useFilePreviews } from '@/composables/useFilePreviews'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import { AtSign, Image as ImageIcon, X } from '@lucide/vue'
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
const { editor, adding, picking, menuOpen, closeMenu, pick, menuKey } = useReferenceMenu()
const searchKinds = ['task', 'post', 'user'] as const
const kinds = [...searchKinds, 'reply'] as const
const draft = computed({
  get: () => drafts.drafts[props.conversationId] ?? [],
  set: value => { drafts.drafts[props.conversationId] = value }
})
const text = computed(() => draft.value.map(part => typeof part === 'string' ? part : '@').join(''))
const picker = ref<HTMLInputElement>()
const source = computed(() => props.context && props.contextTitle !== null ? sourceReference(props.context) : undefined)
watch(text, value => emit('typing', value))

function messagePart(item: string | Reference): Schema<'MessagePart'> {
  if (typeof item === 'string') return { type: 'text', text: item }
  const { type } = item
  switch (type) {
    case 'task': return { type, taskId: item.taskId }
    case 'post': return { type, postId: item.postId }
    case 'user': return { type, userId: item.userId }
    case 'reply': return { type, postId: item.postId, replyId: item.replyId }
    default: throw new Error('私信不支持该引用')
  }
}

const image = shallowRef<File>()
const previews = useFilePreviews(() => image.value ? [image.value] : [])
const { busy, run } = useAction()
const length = computed(() => text.value.length + (source.value && !image.value ? 1 : 0))
const canSend = computed(() => length.value <= 2000 && !busy.value && !props.blocked && (!!image.value || !!text.value.trim()))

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
  event.stopPropagation()
  selectImage(event.clipboardData.files)
}

const wrapped = ref(false)
const expanded = computed(() => wrapped.value || draft.value.some(item => typeof item !== 'string'))
const measure = ref<HTMLElement>()
// 展开后的输入框占满整行，收起条件始终按两侧按钮之间的宽度判断。
watch(measure, (element, _, cleanup) => {
  if (!element) return
  const observer = new ResizeObserver(([entry]) => {
    wrapped.value = entry.contentRect.height > parseFloat(getComputedStyle(element).lineHeight)
  })
  observer.observe(element)
  cleanup(() => observer.disconnect())
})

useUnsavedChanges(() => !!image.value, () => busy.value, { preserveOnQueryChange: true })
useBeforeUnload(() => !!text.value.trim())

async function send() {
  if (!canSend.value) return
  closeMenu()
  const content = text.value.trim() ? draft.value : []
  const file = image.value
  const context = props.contextTitle === null ? undefined : props.context
  await run(async () => {
    if (file) {
      emit('sent', await sendImageMessage(props.conversationId, file, context))
      image.value = undefined
      if (props.context) emit('clearContext')
    }
    if (content.length) {
      const parts = content.map(messagePart)
      if (!file && source.value) parts.unshift(source.value)
      emit('sent', await sendMessage(props.conversationId, { content: parts }))
      if (draft.value === content) draft.value = []
      if (!file && props.context) emit('clearContext')
    }
  })
  if (!window.matchMedia('(pointer: coarse)').matches) editor.value?.focus()
}

</script>

<template>
  <StatusBanner v-if="blocked" tone="warning" text="你已将对方拉黑，解除拉黑后可继续沟通" />
  <div v-else v-click-outside="closeMenu" class="entry">
    <ReferenceMenu v-if="menuOpen" ref="menu" :kinds="kinds" :suggestion="editor?.suggestion" @pick="pick"
      @select="editor?.insert([$event]); editor?.focus()" />
    <ReferencePicker v-if="picking" :kind="picking"
      @select="editor?.insert($event)" @close="picking = undefined; editor?.endPick(); editor?.focus()" />
    <form class="composer" :class="{ expanded }" @submit.prevent="send"
      @dragover.prevent @drop.prevent="selectImage($event.dataTransfer?.files)" @paste.capture="paste">
      <div v-if="context" class="draft-context">
        <ActionWarning v-if="contextTitle === null">{{ context.type === 'POST' ? '帖子' : '任务' }}暂时无法引用，只会发送你的消息。</ActionWarning>
        <BusinessReference v-if="source" :item="namedReference(source, contextTitle)" :removable="!busy"
          remove-label="取消引用" @remove="emit('clearContext')" />
        <button v-else type="button" :disabled="busy" aria-label="取消引用" data-tip="取消引用" @click="emit('clearContext')"><X :size="15" /></button>
      </div>
      <div v-if="image" class="attachment">
        <img :src="previews[0]" alt="待发送图片" />
        <button type="button" :disabled="busy" aria-label="移除图片" data-tip="移除图片" @click="image = undefined"><X :size="15" /></button>
      </div>
      <input ref="picker" type="file" :accept="imageAccept" hidden @change="pickImage" />
      <div class="tools">
        <button type="button" :disabled="busy || !!image" aria-label="选择图片" data-tip="选择图片，也可粘贴或拖入"
          @click="picker?.click()"><ImageIcon :size="21" :stroke-width="1.8" /></button>
        <button type="button" aria-label="添加引用" data-tip="添加引用，也可输入 @" aria-haspopup="menu"
          :aria-expanded="menuOpen" @keydown="menuKey" @click="menuOpen ? closeMenu() : adding = true">
          <AtSign :size="20" :stroke-width="1.8" />
        </button>
      </div>
      <span ref="measure" class="measure" aria-hidden="true" :data-text="text" />
      <ReferenceEditor ref="editor" v-model="draft" class="editor" label="私信消息" placeholder="发消息…" mobile-newline
        :search-kinds="searchKinds" @submit="send" @keydown.capture="menuKey" @focusin="adding = false" />
      <small v-if="length > 1900" class="muted">{{ length }} / 2000</small>
      <button class="send" type="submit" :disabled="!canSend" data-tip="Enter 发送，Shift + Enter 换行">{{ busy ? '发送中' : '发送' }}</button>
    </form>
  </div>
</template>

<style scoped>
.entry { position: relative; }
.entry :deep(.add-menu) { inset-inline: 10px; }
.composer {
  position: relative;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px 12px;
  min-height: 73px;
  padding: 14px 21px;
  max-height: 48dvh;
  overflow-y: auto;
}
button { display: grid; place-items: center; background: none; color: var(--color-text-muted); border: 0; padding: 0; }
button:not(.send):enabled:is(:hover, :focus-visible) { color: var(--color-brand); background: var(--color-brand-soft); }
.tools { display: flex; gap: 3px; margin-left: -5px; }
.tools button, .draft-context button { border-radius: var(--radius-control); }
.tools button { width: 32px; height: 34px; }
.tools button:disabled { opacity: .5; }
.tools [aria-expanded="true"] { color: var(--color-brand); background: var(--color-brand-soft); }
small { justify-self: end; }
.editor, .measure {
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
.editor :deep(.tiptap) { outline: none; max-height: min(120px, 22dvh); overflow-y: auto; white-space: pre-wrap; overflow-wrap: anywhere; }
.composer:focus-within { box-shadow: 0 -1px var(--color-brand-border); }
.expanded .editor { grid-column: 1 / -1; order: -1; padding: 0; border: 0; }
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
  .editor, .measure { border: none; padding: 0; font-size: 16px; }
  .send { padding-inline: 16px; }
}
</style>
