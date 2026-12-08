<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ExternalLink } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatShortDateTime } from '@/composables/presentation'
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
  <article class="msg-row" :class="{ 'msg-row--own': own }">
    <div class="msg-bubble" :class="{ 'msg-bubble--own': own }">
      <router-link v-if="contextTarget" class="msg-context" :to="contextTarget">
        <ExternalLink :size="12" aria-hidden="true" />
        关联{{ message.contextType === 'POST' ? '帖子' : '任务' }} #{{ message.contextId }}
      </router-link>

      <BusinessImage v-if="message.type === 'IMAGE'" :src="message.imageUrl" alt="私聊图片" class="msg-image" />
      <p v-else class="preserve-lines msg-text">{{ message.content }}</p>

      <div class="msg-meta tabular">
        <time v-if="message.createdAt" :datetime="message.createdAt">{{ formatShortDateTime(message.createdAt) }}</time>
        <span v-if="own && read" class="msg-read">已读</span>
        <span v-if="!own" class="msg-report">
          <ReportButton target-type="MESSAGE" :target-id="message.id" />
        </span>
      </div>
    </div>
  </article>
</template>

<style scoped>
.msg-row {
  display: flex;
  justify-content: flex-start;
}

.msg-row--own {
  justify-content: flex-end;
}

.msg-bubble {
  display: grid;
  gap: 6px;
  max-width: min(82%, 540px);
  padding: 10px 14px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 12px 12px 12px 4px;
  box-shadow: var(--shadow-xs);
}

.msg-bubble--own {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  border-radius: 12px 12px 4px 12px;
}

:root[data-style='retro'] .msg-bubble {
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-control);
  box-shadow: var(--shadow-xs);
}

:root[data-style='retro'] .msg-bubble--own {
  border-color: var(--color-border-ink);
}

.msg-context {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 8px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
  width: fit-content;
}

.msg-text {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text);
}

.msg-image {
  width: 220px;
  max-width: 100%;
  height: 160px;
  border-radius: var(--radius-control);
  overflow: hidden;
  border: 1px solid var(--color-border-soft);
}

.msg-meta {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  font-size: 0.7rem;
  color: var(--color-text-muted);
}

.msg-read {
  color: var(--color-brand);
  font-weight: 600;
}

.msg-report {
  opacity: 0.35;
  transition: opacity var(--transition-fast);
}

.msg-bubble:hover .msg-report,
.msg-report:focus-within {
  opacity: 1;
}
</style>
