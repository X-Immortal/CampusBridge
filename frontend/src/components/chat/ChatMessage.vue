<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import ReportButton from '@/components/report/ReportButton.vue'

const props = defineProps<{ message: Schema<'MessageView'>; own: boolean; read: boolean; peer?: string }>()
const router = useRouter()

const contextTarget = computed(() => {
  const { contextType, contextId } = props.message
  if (!contextType || !contextId) return undefined
  const name = contextType === 'POST' ? 'post-detail' : 'task-detail'
  return router.hasRoute(name) ? { name, params: { [contextType === 'POST' ? 'postId' : 'taskId']: contextId } } : undefined
})
</script>

<template>
  <article class="chat-message" :class="{ 'chat-message--own': own }">
    <div class="actions">
      <strong>{{ own ? '我' : peer || '对方' }}</strong>
      <time v-if="message.createdAt" :datetime="message.createdAt" class="muted">{{ formatDateTime(message.createdAt) }}</time>
      <el-tag v-if="own && read" size="small" type="info">已读</el-tag>
    </div>
    <router-link v-if="contextTarget" :to="contextTarget">关联{{ message.contextType === 'POST' ? '帖子' : '任务' }} #{{ message.contextId }}</router-link>
    <BusinessImage v-if="message.type === 'IMAGE'" :src="message.imageUrl" alt="私聊图片" class="business-thumbnail" />
    <span v-else class="preserve-lines">{{ message.content }}</span>
    <ReportButton v-if="!own" target-type="MESSAGE" :target-id="message.id" />
  </article>
</template>

<style scoped>
.chat-message {
  display: grid;
  justify-items: start;
  gap: 6px;
  margin-inline-end: auto;
  max-width: min(88%, 580px);
  padding: 10px 14px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
}
.chat-message--own {
  background: var(--color-surface-muted);
  border-color: var(--color-border-ink);
  box-shadow: 2px 2px 0 var(--color-border-ink);
  margin-inline: auto 0;
}
</style>
