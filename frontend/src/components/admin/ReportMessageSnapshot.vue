<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed } from 'vue'
import { reportImageUrl } from '@/api/admin'
import type { Schema } from '@/api/types'
import { messageTypes } from '@/constants/inbox'
import BusinessImage from '@/components/shared/BusinessImage.vue'

const props = defineProps<{
  reportId: number
  snapshot: Schema<'ReportView'>['evidenceSnapshot']
  files?: number[] | null
}>()

function record(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function evidenceText(part: unknown) {
  if (!record(part)) return ''
  switch (part.type) {
    case 'text': return typeof part.text === 'string' ? part.text : ''
    case 'task': return '[任务 #' + part.taskId + ']'
    case 'post': return '[帖子 #' + part.postId + ']'
    case 'user': return '[同学 #' + part.userId + ']'
    case 'reply': return '[帖子 #' + part.postId + ' 的回复 #' + part.replyId + ']'
    default: return ''
  }
}

const media = new Map<string, string>(Object.entries(messageTypes))
const messages = computed(() => {
  const items: unknown = props.snapshot.messages
  if (!Array.isArray(items)) return []
  return items.filter(record).map(item => ({
    id: typeof item.id === 'number' ? item.id : undefined,
    senderId: typeof item.senderId === 'number' ? item.senderId : undefined,
    time: typeof item.createdAt === 'string' ? formatDateTime(item.createdAt) : undefined,
    text: Array.isArray(item.parts) ? item.parts.map(evidenceText).join('') : undefined,
    media: typeof item.type === 'string' ? media.get(item.type) : undefined,
    isTarget: item.id === props.snapshot.targetMessageId,
    fileId: typeof item.fileId === 'number' && props.files?.includes(item.fileId) ? item.fileId : undefined
  }))
})
const remainingFiles = computed(() => (props.files ?? []).filter(fileId => !messages.value.some(item => item.fileId === fileId)))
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
          <el-tag v-if="message.media" effect="plain">{{ message.media }}</el-tag>
        </div>
        <p v-if="message.text" class="preserve-lines">{{ message.text }}</p>
        <BusinessImage v-if="message.fileId" :src="reportImageUrl(reportId, message.fileId)" alt="消息证据图片" class="business-thumbnail" />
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
