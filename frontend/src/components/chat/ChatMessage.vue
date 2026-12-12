<script setup lang="ts">
import { computed, ref } from 'vue'
import { ChevronRight, ClipboardList, FileText, MoreHorizontal } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import ChatAvatar from './ChatAvatar.vue'

const props = defineProps<{
  message: Schema<'MessageView'>
  own: boolean
  read: boolean
  name?: string
  avatar?: string
  contextTitle?: string | null
}>()
defineEmits<{ report: [id: number] }>()

const more = ref<HTMLButtonElement>()
function showTouchActions(event: MouseEvent) {
  if (event.target instanceof Element && event.target.closest('a, button, .msg-image')) return
  if (window.matchMedia('(hover: none)').matches && !window.getSelection()?.toString()) more.value?.click()
}

const contextTarget = computed(() => {
  const { contextType, contextId } = props.message
  if (!contextType || !contextId) return
  return contextType === 'POST'
    ? { name: 'post-detail', params: { postId: contextId } }
    : { name: 'task-detail', params: { taskId: contextId } }
})
const source = computed(() => props.message.contextType === 'POST' ? '帖子' : '任务')
</script>

<template>
  <article class="msg-row" @click="showTouchActions" :class="{ 'msg-row--own': own }" :aria-label="own ? '我' : name">
    <router-link v-if="message.senderId" class="msg-avatar" :to="{ name: 'user-profile', params: { userId: message.senderId } }"
      :aria-label="own ? '我的主页' : (name || '同学') + '的主页'">
      <ChatAvatar :src="avatar" :name="name" :user-id="message.senderId" :own="own" />
    </router-link>
    <div class="msg-bubble" :class="{ 'msg-bubble--image': message.type === 'IMAGE' }"
      :title="formatDateTime(message.createdAt)">
      <template v-if="contextTarget">
        <span v-if="contextTitle === null" class="msg-context muted">该{{ source }}暂不可见</span>
        <router-link v-else class="msg-context" :to="contextTarget" :title="contextTitle || '查看' + source">
          <component :is="message.contextType === 'POST' ? FileText : ClipboardList" :size="15" />
          <span>{{ contextTitle || '查看' + source }}</span>
          <ChevronRight :size="15" />
        </router-link>
      </template>
      <BusinessImage v-if="message.type === 'IMAGE'" :src="message.imageUrl" alt="私聊图片" class="msg-image" fit="contain" />
      <p v-else class="preserve-lines msg-text">{{ message.content }}</p>
    </div>
    <div class="msg-tools">
      <span v-if="own && read" class="msg-read">已读</span>
      <el-popover trigger="click" placement="top" width="auto">
        <template #reference>
          <button ref="more" type="button" class="msg-more" aria-label="查看消息时间和操作"><MoreHorizontal :size="16" /></button>
        </template>
        <time :datetime="message.createdAt">{{ formatDateTime(message.createdAt) }}</time>
        <el-button v-if="!own && message.id" type="primary" link @click="$emit('report', message.id)">举报</el-button>
      </el-popover>
    </div>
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
.msg-context {
  display: flex;
  align-items: center;
  gap: 7px;
  padding-bottom: 6px;
  margin-bottom: 6px;
  border-bottom: 1px solid var(--color-brand-glow);
  font-size: .8125rem;
}
a.msg-context { color: #723980; font-weight: 500; }
a.msg-context:hover span { text-decoration: underline; }
.msg-context svg { flex: none; }
.msg-context span { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; margin-right: auto; }
.msg-text { margin: 0; text-wrap: pretty; }
.msg-bubble--image:not(:has(.msg-context)) { background: none; padding: 0; }
.msg-image { display: block; width: 181px; max-width: 100%; border-radius: 9px; }
.msg-image :deep(img) { display: block; height: auto; max-height: 220px; }
.msg-tools { align-self: center; display: flex; align-items: center; gap: 4px; color: var(--color-text-muted); }
.msg-row--own .msg-tools { flex-direction: row-reverse; }
.msg-read { white-space: nowrap; font-size: .6875rem; }
.msg-more {
  display: grid;
  place-items: center;
  width: 24px;
  height: 28px;
  background: none;
  border: 0;
  padding: 0;
  color: inherit;
}
.msg-more:hover { color: var(--color-brand); }
time { font-size: var(--font-size-xs); }
time + button { margin-left: 12px; }
.msg-more { opacity: 0; }
.msg-more:focus-visible, .msg-more[aria-expanded="true"] { opacity: 1; }
@media (hover: hover) {
  .msg-row:hover .msg-more { opacity: 1; }
}
@media (hover: none) {
  .msg-more { height: 36px; }
  .msg-row:has(.msg-image) .msg-more { opacity: 1; }
}
@media (max-width: 780px) {
  .msg-row { --chat-avatar-size: 32px; gap: 9px; }
  .msg-bubble { max-width: 75%; padding: 10px 12px; }
  .msg-context { font-size: var(--font-size-xs); }
  .msg-tools, .msg-row--own .msg-tools { flex-direction: column; gap: 0; }
}
</style>
