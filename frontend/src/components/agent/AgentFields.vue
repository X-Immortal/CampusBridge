<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed } from 'vue'
import { postStatuses } from '@/constants/community'
import { taskCategories, matchingModes, rewardTypes, taskStatuses, cancellationReasons, taskRoles, applicationStatuses } from '@/constants/task'

const props = defineProps<{ data: unknown; labels?: Record<string, string>; submission?: string }>()
const keys: Record<string, string> = {
  taskId: '任务编号', draftId: '草稿编号', applicationId: '申请编号', proofId: '凭证编号', postId: '帖子编号',
  userId: '用户编号', negotiationId: '解除申请编号', parentReplyId: '回复对象', replyId: '回复编号', notificationId: '通知编号',
  draftVersion: '草稿版本', termsVersion: '约定版本', title: '标题', content: '正文', description: '说明', message: '留言',
  category: '任务类型', matchingMode: '接单方式', rewardType: '报酬方式', rewardAmount: '报酬', location: '地点',
  deliveryLocation: '交付地点', campus: '校区', deadline: '截止时间', deliveryDeadline: '交付期限', recruitmentDeadline: '招募期限',
  requiresProof: '要求提交凭证', completionStandard: '验收要求', routeHint: '私密交付提示', rewardDescription: '报酬说明',
  newDeliveryDeadline: '新交付期限', rejectReason: '退回原因', rejectionReason: '拒绝理由', evidence: '举证内容',
  privateHint: '私密提示', reason: '原因', action: '操作', rating: '评分', comment: '评价', tags: '标签',
  createdAt: '创建时间', updatedAt: '更新时间', cancelledAt: '取消时间', completedAt: '完成时间', acceptedAt: '接单时间',
  submittedAt: '提交时间', rejectedAt: '退回时间', handledAt: '处理时间', autoConfirmAt: '自动验收时间',
  cancellationReason: '取消原因', candidateCount: '申请人数', requesterId: '发布人编号', requesterName: '发布人',
  providerId: '接单人编号', providerName: '接单人', applicantId: '申请人编号', submitterId: '提交人编号', myRole: '我的身份',
  authorId: '作者编号', authorName: '作者', rootReplyId: '一级回复编号', childCount: '评论数', imageCount: '图片数',
  likeCount: '点赞数', markCount: '收藏数', replyCount: '回复数', viewerLiked: '已点赞', viewerMarked: '已收藏',
  nickname: '昵称', verified: '已实名', college: '院系', bio: '个人介绍', interestTags: '兴趣标签', skillTags: '技能标签',
  maskedStudentNumber: '学号', followerCount: '粉丝数', followingCount: '关注数', mutualFollow: '互相关注',
  followedByCurrentUser: '已关注', checkedInToday: '今日已签到', balance: '可用积分', frozenBalance: '冻结积分',
  conversationId: '会话编号', messageId: '消息编号', fileId: '文件编号', total: '总数', page: '页码', size: '每页条数',
  status: '状态', id: '编号', name: '名称', context: '提交内容', fields: '字段', note: '备注'
}
const names: Record<string, string> = {
  ...taskCategories, ...matchingModes, ...rewardTypes, ...taskStatuses, ...postStatuses, ...taskRoles, ...cancellationReasons,
  ACCEPT: '同意', REJECT: '拒绝', WITHDRAW: '撤回'
}
const entries = computed(() => props.data && typeof props.data === 'object' && !Array.isArray(props.data)
  ? Object.entries(props.data) : [])
function display(value: unknown, key?: string) {
  if (key && typeof value === 'string') {
    if (key === 'status' && entries.value.some(([k]) => k === 'applicantId') && Object.hasOwn(applicationStatuses, value)) {
      return applicationStatuses[value as keyof typeof applicationStatuses]
    }
    if (['category', 'matchingMode', 'rewardType', 'status', 'myRole', 'cancellationReason', 'action'].includes(key)
      && Object.hasOwn(names, value)) return names[value]
    if ((key === 'deadline' || key.endsWith('Deadline') || key.endsWith('At')) && Object.hasOwn(keys, key) && value) return formatDateTime(value)
  }
  if (Array.isArray(value)) return value.map(item => typeof item === 'object' ? JSON.stringify(item) : item).join('、')
  if (value === null || value === undefined) return '未填写'
  if (typeof value === 'boolean') return value ? '是' : '否'
  return typeof value === 'object' ? JSON.stringify(value, null, 2) : String(value)
}
</script>

<template>
  <dl v-if="entries.length" :class="{ submitted: submission }">
    <div v-for="[key, value] in entries" :key="key">
      <dt>{{ labels && Object.hasOwn(labels, key) ? labels[key] : Object.hasOwn(keys, key) ? keys[key] : key }}</dt>
      <dd>{{ display(value, key) }}</dd>
    </div>
  </dl>
  <span v-else-if="data !== undefined">{{ display(data) }}</span>
  <span v-if="submission">{{ submission }}</span>
</template>

<style scoped>
dl { display: grid; grid-template-columns: fit-content(35%) 1fr; gap: 6px 14px; margin: 8px 0; font-size: var(--font-size-sm); overflow-wrap: anywhere; }
dl > div { display: contents; }
.submitted { display: flex; flex-wrap: wrap; gap: 2px 16px; margin: 0 0 2px; color: var(--color-text-muted); }
.submitted > div { display: flex; align-items: baseline; gap: 6px; min-width: 0; }
.submitted dt { flex: none; max-width: 8em; }
dt { color: var(--color-text-muted); }
dd { white-space: pre-wrap; margin: 0; }
</style>
