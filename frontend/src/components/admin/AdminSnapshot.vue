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
  college: '院系', interestTags: '兴趣标签', skillTags: '技能标签',
  campus: '校区', location: '取件地点', deliveryLocation: '交付地点', routeHint: '路线与交付提示',
  completionStandard: '完成标准', rewardDescription: '报酬说明', taskId: '任务编号',
  tags: '话题标签', postId: '所属帖子编号', postTitle: '所属帖子标题', category: '品类',
  status: '当时状态', conversationId: '会话编号', targetMessageId: '被举报消息编号'
}
const categories: Record<string, string> = taskCategories
const statuses: Record<string, string> = { ...postStatuses, ...taskStatuses }
const fields = computed(() => Object.entries(props.snapshot ?? {}).filter(([key, value]) => {
  if (key === 'termsVersion') return false
  return value !== null && value !== undefined && value !== '' && !(key === 'messages' && Array.isArray(value))
}))

const readingKeys = new Set(['content', 'bio', 'description', 'completionStandard', 'rewardDescription', 'routeHint'])
const heading = computed(() => props.snapshot?.title || props.snapshot?.nickname)
const reading = computed(() => fields.value.filter(([key]) => readingKeys.has(key)))
const metadata = computed(() => fields.value.filter(([key]) => !readingKeys.has(key) && !['title', 'nickname', 'tags'].includes(key)))

function display(key: string, value: unknown) {
  if (['tags', 'interestTags', 'skillTags'].includes(key) && Array.isArray(value)) {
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
  <article v-if="fields.length" class="snapshot">
    <h2 v-if="heading" class="snapshot__title">{{ heading }}</h2>
    <div v-if="snapshot?.tags" class="snapshot__tags">{{ display('tags', snapshot.tags) }}</div>
    <section v-for="[key, value] in reading" :key="key" class="snapshot__section">
      <h3 v-if="key !== 'content'">{{ labels[key] }}</h3>
      <p class="preserve-lines">{{ display(key, value) }}</p>
    </section>
    <dl v-if="metadata.length" class="snapshot__metadata">
      <div v-for="[key, value] in metadata" :key="key">
        <dt>{{ labels[key] ?? key }}</dt>
        <dd class="preserve-lines">{{ display(key, value) }}</dd>
      </div>
    </dl>
  </article>
</template>

<style scoped>
.snapshot { display: grid; gap: 20px; min-width: 0; }
.snapshot__title { margin: 0; font-size: var(--font-size-xl); line-height: 1.45; overflow-wrap: anywhere; }
.snapshot__tags { color: var(--color-brand); }
.snapshot__section { max-width: 75ch; }
.snapshot__section h3 { margin: 0 0 8px; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.snapshot__section p { margin: 0; line-height: 1.8; overflow-wrap: anywhere; }
.snapshot__metadata { display: flex; flex-wrap: wrap; gap: 16px 32px; margin: 0; font-size: var(--font-size-sm); }
.snapshot__metadata div { display: grid; gap: 4px; min-width: 100px; }
.snapshot__metadata dt { color: var(--color-text-muted); }
.snapshot__metadata dd { margin: 0; overflow-wrap: anywhere; }
</style>
