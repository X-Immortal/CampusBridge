<script setup lang="ts">
import { ClickOutside as vClickOutside } from 'element-plus'
import { maxDraftImages } from '@/components/references/draftImage'
import ReferenceEditor from '@/components/references/ReferenceEditor.vue'
import ReferenceMenu from '@/components/references/ReferenceMenu.vue'
import ReferencePicker from '@/components/references/ReferencePicker.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'
import { useComposerWrap } from '@/composables/useComposerWrap'
import { useReferenceMenu } from '@/composables/useReferenceMenu'
import { namedReference, type Reference } from '@/composables/references'
import type { ChatSource } from '@/composables/useChatTitles'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { computed, ref, shallowRef, watch } from 'vue'
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import { AtSign, Image as ImageIcon, X } from '@lucide/vue'
import { sendMessage } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useBeforeUnload, useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { useChatDraftsStore } from '@/stores/chatDrafts'

const props = defineProps<{
  conversationId: number
  source?: ChatSource
  sourceTitle?: string | null
  blocked: boolean
}>()
const emit = defineEmits<{ sent: [message: Schema<'MessageView'>]; typing: [value: string]; clearSource: [] }>()
const drafts = useChatDraftsStore()
const { editor, adding, picking, menuOpen, closeMenu, pick, closePicker, menuKey } = useReferenceMenu()
const searchKinds = ['task', 'post', 'user'] as const
const kinds = [...searchKinds, 'reply'] as const
const draft = shallowRef<(string | Reference | File)[]>(drafts.drafts[props.conversationId] ?? [])
const inlineText = computed(() => draft.value.filter((part): part is string | Reference => !(part instanceof File)))
watch(inlineText, parts => { drafts.drafts[props.conversationId] = parts })
const uploading = ref(0)
const imageLimit = computed(() => maxDraftImages - uploading.value)
const imageCount = computed(() => draft.value.length - inlineText.value.length)
const imagesFull = computed(() => imageCount.value >= imageLimit.value)
const text = computed(() => inlineText.value.map(part => typeof part === 'string' ? part : '@').join(''))
const picker = ref<HTMLInputElement>()
const source = computed(() => props.sourceTitle === null ? undefined : props.source)
watch(text, value => emit('typing', value))

function messagePart(item: string | Reference): Schema<'MessageInput'> {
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

const { busy, run } = useAction()
const length = computed(() => text.value.length + (source.value ? 1 : 0))
const canSend = computed(() => !busy.value && !props.blocked && length.value <= 2000
  && (imageCount.value > 0 || !!text.value.trim()))

function selectImages(files?: FileList | null, drop?: DragEvent) {
  if (!files?.length) return
  const selected = Array.from(files)
  const error = selected.map(imageError).find(Boolean)
  if (error) return notify('warning', error)
  editor.value?.insertImages(selected, drop)
}

function pickImage() {
  selectImages(picker.value?.files)
  if (picker.value) picker.value.value = ''
}

function paste(event: ClipboardEvent) {
  if (!event.clipboardData?.files.length) return
  event.preventDefault()
  event.stopPropagation()
  selectImages(event.clipboardData.files)
}

const wrapped = useComposerWrap()
const expanded = computed(() => wrapped.value || draft.value.some(item => typeof item !== 'string'))

useUnsavedChanges(() => imageCount.value > 0, () => busy.value, { preserveOnQueryChange: true })
useBeforeUnload(() => !!text.value.trim())

async function send() {
  if (!canSend.value) return
  closeMenu()
  const current = draft.value
  const files: File[] = []
  const content: Schema<'MessageInput'>[] = []
  if (source.value) content.push(source.value)
  const imagesOnly = !text.value.trim()
  for (const part of current) {
    if (part instanceof File) {
      content.push({ type: 'image', index: files.length })
      files.push(part)
    } else if (!imagesOnly) content.push(messagePart(part))
  }
  if (!window.matchMedia('(pointer: coarse)').matches) editor.value?.focus()
  uploading.value = files.length
  draft.value = []
  const sent = await run(async () => {
    emit('sent', await sendMessage(props.conversationId, { content }, files))
    if (props.source) emit('clearSource')
  })
  uploading.value = 0
  if (!sent) draft.value = draft.value.length ? [...current, '\n', ...draft.value] : current
}

defineExpose({ selectImages, imagesFull })
</script>

<template>
  <StatusBanner v-if="blocked" tone="warning" text="你已将对方拉黑，解除拉黑后可继续沟通" />
  <div v-else v-click-outside="closeMenu" class="entry">
    <ReferenceMenu v-if="menuOpen" ref="menu" :kinds="kinds" :suggestion="editor?.suggestion" @pick="pick"
      @select="editor?.insert([$event]); editor?.focus()" />
    <ReferencePicker v-if="picking" :kind="picking"
      @select="editor?.insert($event)" @close="closePicker" />
    <form class="composer" :class="{ expanded }" @submit.prevent="send"
      @paste.capture="paste">
      <div v-if="props.source && !busy" class="draft-source">
        <ActionWarning v-if="sourceTitle === null">{{ props.source.type === 'post' ? '帖子' : '任务' }}暂时无法引用，只会发送你的消息。</ActionWarning>
        <BusinessReference v-if="source" :item="namedReference(source, sourceTitle)" removable
          remove-label="取消引用" @remove="emit('clearSource')" />
        <button v-else type="button" aria-label="取消引用" data-tip="取消引用" @click="emit('clearSource')"><X :size="15" /></button>
      </div>
      <input ref="picker" type="file" multiple :accept="imageAccept" hidden @change="pickImage" />
      <div class="tools">
        <button type="button" :disabled="imagesFull" aria-label="选择图片" data-tip="选择图片，也可粘贴或拖入"
          @click="picker?.click()"><ImageIcon :size="21" :stroke-width="1.8" /></button>
        <button type="button" aria-label="添加引用" data-tip="添加引用，也可输入 @" aria-haspopup="menu"
          :aria-expanded="menuOpen" @keydown="menuKey" @click="menuOpen ? closeMenu() : adding = true">
          <AtSign :size="20" :stroke-width="1.8" />
        </button>
      </div>
      <span ref="measure" class="measure" aria-hidden="true" :data-text="text" />
      <ReferenceEditor ref="editor" v-model="draft" class="editor" label="私信消息" placeholder="发消息…" mobile-newline :image-limit="imageLimit"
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
.tools button, .draft-source button { border-radius: var(--radius-control); }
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
.draft-source {
  grid-column: 1 / -1;
  order: -2;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: .8125rem;
  color: var(--color-brand);
}
.draft-source button { padding: 4px; }
@media (max-width: 780px) {
  .composer { padding: 12px 16px max(12px, env(safe-area-inset-bottom)); min-height: 65px; }
  .editor, .measure { border: none; padding: 0; font-size: 16px; }
  .send { padding-inline: 16px; }
}
</style>
