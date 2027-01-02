<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'
import { namedReference, referenceKinds } from '@/composables/references'
import type { ChatReference } from '@/composables/useChatTitles'
import { Flag } from '@lucide/vue'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import ChatAvatar from './ChatAvatar.vue'

defineProps<{
  message: Schema<'MessageView'>
  own: boolean
  read: boolean
  name?: string | null
  avatar?: string | null
  titleFor: (item: ChatReference) => string | null | undefined
}>()
defineEmits<{ report: [id: number] }>()
</script>

<template>
  <article class="msg-row" :class="{ 'msg-row--own': own }" :aria-label="own ? '我' : name || '同学'">
    <BrowseLink v-if="message.senderId" class="msg-avatar" :to="{ name: 'user-profile', params: { userId: message.senderId } }"
      :aria-label="own ? '我的主页' : (name || '同学') + '的主页'">
      <ChatAvatar :src="avatar" :name="name" :user-id="message.senderId" :own="own" />
    </BrowseLink>
    <div class="msg-bubble" :class="{ 'msg-bubble--image': message.type === 'IMAGE' }">
      <p v-if="message.content.length" class="preserve-lines msg-text">
        <template v-for="(part, index) in message.content" :key="index">
          <template v-if="part.type === 'text'">{{ part.text }}</template>
          <span v-else-if="titleFor(part) === null" class="muted">该{{ referenceKinds[part.type].name }}暂不可见</span>
          <BusinessReference v-else :item="namedReference(part, titleFor(part))" wrap />
        </template>
      </p>
      <BusinessImage v-if="message.type === 'IMAGE'" :src="message.imageUrl" alt="私信图片" class="msg-image" fit="contain" />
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
.msg-text + .msg-image { margin-top: 6px; }
.msg-bubble--image:not(:has(.msg-text)) { background: none; padding: 0; }
.msg-image { display: block; width: 181px; max-width: 100%; border-radius: 9px; }
.msg-image :deep(img) { display: block; height: auto; max-height: 220px; }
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
