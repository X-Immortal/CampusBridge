<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed } from 'vue'
import { reportImageUrl } from '@/api/admin'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'

const props = defineProps<{
  reportId: string
  snapshot: Schema<'ReportView'>['evidenceSnapshot']
  files?: string[] | null
}>()

function record(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function evidencePart(part: unknown) {
  if (!record(part)) return ''
  switch (part.type) {
    case 'image': return typeof part.fileId === 'string' && props.files?.includes(part.fileId) ? { fileId: part.fileId } : '[图片]'
    case 'text': return typeof part.text === 'string' ? part.text : ''
    case 'task': return '[任务 #' + part.taskId + ']'
    case 'post': return '[帖子 #' + part.postId + ']'
    case 'user': return '[同学 #' + part.userId + ']'
    case 'reply': return '[帖子 #' + part.postId + ' 的回复 #' + part.replyId + ']'
    default: return ''
  }
}

const messages = computed(() => {
  const items: unknown = props.snapshot.messages
  if (!Array.isArray(items)) return []
  return items.filter(record).map(item => ({
    id: typeof item.id === 'string' ? item.id : undefined,
    senderId: typeof item.senderId === 'string' ? item.senderId : undefined,
    time: typeof item.createdAt === 'string' ? formatDateTime(item.createdAt) : undefined,
    parts: Array.isArray(item.parts) ? item.parts.map(evidencePart) : [],
    isTarget: item.id === props.snapshot.targetMessageId
  }))
})
const remainingFiles = computed(() => (props.files ?? []).filter(id => !messages.value.some(item => item.parts.some(part => typeof part === 'object' && part.fileId === id))))
</script>

<template>
  <div class="stack">
    <el-timeline v-if="messages.length">
      <el-timeline-item
        v-for="(message, index) in messages" :key="message.id ?? index"
        :timestamp="message.time" :type="message.isTarget ? 'danger' : 'primary'"
      >
        <div class="actions">
          <span>发送人 {{ message.senderId ?? '—' }}</span>
          <el-tag v-if="message.isTarget" type="danger" effect="plain">被举报消息</el-tag>
        </div>
        <div class="preserve-lines">
          <template v-for="(part, i) in message.parts" :key="i">
            <BusinessImage v-if="typeof part === 'object'" :src="reportImageUrl(reportId, part.fileId)" alt="消息证据图片" class="business-thumbnail" />
            <template v-else>{{ part }}</template>
          </template>
        </div>
      </el-timeline-item>
    </el-timeline>
    <div v-if="remainingFiles.length" class="actions">
      <BusinessImage
        v-for="fileId in remainingFiles" :key="fileId" :src="reportImageUrl(reportId, fileId)"
        alt="举报证据图片" class="business-thumbnail"
      />
    </div>
  </div>
</template>
