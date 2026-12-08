<script setup lang="ts">
import type { Schema } from '@/api/types'
import { postStatuses } from '@/constants/community'
import { taskCategories, taskStatuses } from '@/constants/task'
import { computed } from 'vue'

const props = defineProps<{
  snapshot?: Schema<'ReportView'>['evidenceSnapshot'] | Schema<'ReviewTicketView'>['textSnapshot']
  targetType?: Schema<'ReportView'>['targetType']
}>()

const labels: Record<string, string> = {
  title: '标题', content: '正文', nickname: '昵称', bio: '简介', description: '任务说明',
  campus: '校区', location: '取件地点', deliveryLocation: '交付地点', routeHint: '路线与交付提示',
  completionStandard: '完成标准', rewardDescription: '报酬说明', taskId: '任务编号',
  tags: '话题标签', postId: '所属帖子编号', postTitle: '所属帖子标题', category: '品类',
  status: '当时状态', conversationId: '会话编号', targetMessageId: '被举报消息编号'
}
const categories: Record<string, string> = taskCategories
const statuses: Record<string, string> = { ...postStatuses, ...taskStatuses }
const fields = computed(() => Object.entries(props.snapshot ?? {}).filter(([key, value]) => {
  return value !== null && value !== undefined && value !== '' && !(key === 'messages' && Array.isArray(value))
}))

function display(key: string, value: unknown) {
  if (key === 'tags' && Array.isArray(value)) {
    return value.filter((tag): tag is string => typeof tag === 'string').map(tag => '#' + tag).join('  ') || '无'
  }
  if (typeof value === 'string') {
    if (key === 'category' && props.targetType === 'TASK') return categories[value] ?? value
    if (key === 'status') return statuses[value] ?? value
    return value
  }
  return typeof value === 'object' ? JSON.stringify(value, null, 2) : String(value)
}
</script>

<template>
  <el-descriptions v-if="fields.length" :column="1" border>
    <el-descriptions-item v-for="[key, value] in fields" :key="key" :label="labels[key] ?? key">
      <span class="preserve-lines">{{ display(key, value) }}</span>
    </el-descriptions-item>
  </el-descriptions>
</template>
