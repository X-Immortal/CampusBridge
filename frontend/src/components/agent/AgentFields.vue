<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed } from 'vue'
import { taskCategories, matchingModes, rewardTypes, taskStatuses } from '@/constants/task'

const props = defineProps<{ data: unknown; labels?: Record<string, string> }>()
const keys: Record<string, string> = {
  taskId: '任务编号', draftId: '草稿编号', applicationId: '申请编号', proofId: '凭证编号', postId: '帖子编号',
  userId: '用户编号', negotiationId: '解除申请编号', parentReplyId: '回复对象', replyId: '回复编号', notificationId: '通知编号',
  draftVersion: '草稿版本', termsVersion: '约定版本', title: '标题', content: '正文', description: '说明', message: '留言',
  category: '任务类型', matchingMode: '接单方式', rewardType: '报酬方式', rewardAmount: '报酬', location: '地点',
  campus: '校区', deadline: '截止时间', deliveryDeadline: '交付期限', recruitmentDeadline: '招募期限',
  requiresProof: '要求提交凭证', completionStandard: '验收要求', routeHint: '私密交付提示', rewardDescription: '报酬说明',
  newDeliveryDeadline: '新交付期限', rejectReason: '退回原因', rejectionReason: '拒绝理由', evidence: '举证内容',
  privateHint: '私密提示', reason: '原因', action: '操作', rating: '评分', comment: '评价', tags: '标签',
  status: '状态', id: '编号', name: '名称', context: '提交内容', fields: '字段', note: '备注'
}
const names: Record<string, string> = { ...taskCategories, ...matchingModes, ...rewardTypes, ...taskStatuses }
const entries = computed(() => props.data && typeof props.data === 'object' && !Array.isArray(props.data)
  ? Object.entries(props.data) : [])
function display(value: unknown, key?: string) {
  if (key && typeof value === 'string') {
    if (['category', 'matchingMode', 'rewardType', 'status'].includes(key) && Object.hasOwn(names, value)) return names[value]
    if (['deadline', 'deliveryDeadline', 'newDeliveryDeadline'].includes(key) && value) return formatDateTime(value)
  }
  if (Array.isArray(value)) return value.map(item => typeof item === 'object' ? JSON.stringify(item) : item).join('、')
  if (value === null || value === undefined) return '未填写'
  if (typeof value === 'boolean') return value ? '是' : '否'
  return typeof value === 'object' ? JSON.stringify(value, null, 2) : String(value)
}
</script>

<template>
  <dl v-if="entries.length">
    <template v-for="[key, value] in entries" :key="key">
      <dt>{{ labels && Object.hasOwn(labels, key) ? labels[key] : Object.hasOwn(keys, key) ? keys[key] : key }}</dt>
      <dd>{{ display(value, key) }}</dd>
    </template>
  </dl>
  <span v-else>{{ display(data) }}</span>
</template>

<style scoped>
dl { display: grid; grid-template-columns: fit-content(35%) 1fr; gap: 6px 14px; margin: 8px 0; font-size: var(--font-size-sm); overflow-wrap: anywhere; }
dt { color: var(--color-text-muted); }
dd { white-space: pre-wrap; margin: 0; }
</style>
