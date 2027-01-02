<script setup lang="ts">
import { computed } from 'vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'
import { namedReference, referenceKinds } from '@/composables/references'
import type { ChatReference } from '@/composables/useChatTitles'
import { Flag } from '@lucide/vue'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import ChatAvatar from './ChatAvatar.vue'

const props = defineProps<{
  message: Schema<'MessageView'>
  own: boolean
  read: boolean
  name?: string | null
  avatar?: string | null
  titleFor: (item: ChatReference) => string | null | undefined
}>()
defineEmits<{ report: [id: number] }>()
type Part = Schema<'MessagePart'>
type Row = { type: 'images'; items: Schema<'MessageImage'>[] }
  | { type: 'text'; items: Exclude<Part, { type: 'image' }>[] }

const rows = computed(() => {
  const groups: Row[] = []
  for (const part of props.message.content) {
    const last = groups.at(-1)
    if (part.type === 'image') {
      if (last?.type === 'images') last.items.push(part)
      else groups.push({ type: 'images', items: [part] })
    } else if (last?.type === 'text') last.items.push(part)
    else groups.push({ type: 'text', items: [part] })
  }
  return groups
})
</script>

<template>
  <article class="msg-row" :class="{ 'msg-row--own': own }" :aria-label="own ? '我' : name || '同学'">
    <BrowseLink v-if="message.senderId" class="msg-avatar" :to="{ name: 'user-profile', params: { userId: message.senderId } }"
      :aria-label="own ? '我的主页' : (name || '同学') + '的主页'">
      <ChatAvatar :src="avatar" :name="name" :user-id="message.senderId" :own="own" />
    </BrowseLink>
    <div class="msg-bubble" :class="{ 'msg-bubble--image': rows.length === 1 && rows[0].type === 'images' }">
      <template v-for="(row, i) in rows" :key="i">
        <div v-if="row.type === 'images'" class="msg-images" :class="{ pair: row.items.length === 2 || row.items.length === 4 }">
          <BusinessImage v-for="image in row.items" :key="image.fileId" :src="image.imageUrl" alt="私信图片"
            class="msg-image" :fit="row.items.length === 1 ? 'contain' : 'cover'" />
        </div>
        <p v-else class="preserve-lines msg-text">
          <template v-for="(part, index) in row.items" :key="index">
            <template v-if="part.type === 'text'">{{ part.text }}</template>
            <span v-else-if="titleFor(part) === null" class="muted">该{{ referenceKinds[part.type].name }}暂不可见</span>
            <BusinessReference v-else :item="namedReference(part, titleFor(part))" wrap />
          </template>
        </p>
      </template>
    </div>
    <span v-if="own && read" class="msg-read">已读</span>
    <button v-if="!own && message.id" type="button" class="msg-report" aria-label="举报这条消息"
      data-tip="举报这条消息" @click="$emit('report', message.id)">
      <Flag :size="15" aria-hidden="true" />
    </button>
  </article>
</template>

<style scoped>
.msg-row {
  --chat-avatar-size: 34px;
  display: flex;
  align-items: flex-start;
  gap: 11px;
}
.msg-row--own { flex-direction: row-reverse; }
.msg-avatar { display: flex; flex: none; border-radius: 50%; }
.msg-bubble {
  max-width: min(67%, 428px);
  padding: 10px 14px;
  font-size: var(--font-size-base);
  line-height: 1.58;
  background: var(--color-surface);
  border-radius: 4px 12px 12px;
  box-shadow: var(--shadow-xs);
}
.msg-row--own .msg-bubble { color: #32213f; background: #e7d8f1; border-radius: 12px 4px 12px 12px; }
.msg-text { margin: 0; text-wrap: pretty; overflow-wrap: anywhere; }
.msg-bubble > * + * { margin-top: 7px; }
.msg-row .msg-bubble--image { background: none; padding: 0; box-shadow: none; }
.msg-images { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 4px; width: 320px; max-width: 100%; }
.msg-images.pair { grid-template-columns: repeat(2, minmax(0, 1fr)); width: 252px; }
.msg-images:has(> :only-child) { display: block; width: 181px; }
.msg-image { display: block; width: 100%; border-radius: 8px; }
.msg-image:not(:only-child) { aspect-ratio: 1; }
.msg-image:only-child :deep(img) { display: block; height: auto; max-height: 220px; }
.msg-read, .msg-report { align-self: center; color: var(--color-text-muted); }
.msg-read { white-space: nowrap; font-size: .6875rem; }
.msg-report {
  display: grid;
  place-items: center;
  flex: none;
  width: 32px;
  height: 36px;
  background: none;
  border: 0;
  padding: 0;
}
.msg-report:is(:hover, :focus-visible) { color: var(--color-brand); background: var(--color-brand-soft); border-radius: var(--radius-control); }
@media (hover: hover) {
  .msg-row:not(:hover) .msg-report:not(:focus-visible) { opacity: 0; }
}
@media (max-width: 780px) {
  .msg-row { --chat-avatar-size: 32px; gap: 9px; }
  .msg-bubble { max-width: 75%; padding: 10px 12px; }
}
</style>
