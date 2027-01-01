<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import { computed } from 'vue'
import {
  ArrowRightLeft, ArrowUpRight, Bell, CircleCheckBig, ClipboardList, FileText,
  MessageSquare, MoreHorizontal, Plus, Reply, Trash2
} from '@lucide/vue'
import type { Schema } from '@/api/types'
import { noticeTime, notificationTitle } from '@/composables/presentation'
import ChatAvatar from './ChatAvatar.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'

type Notice = Schema<'NotificationView'>
const props = defineProps<{ notice: Notice; busy: boolean; hasTarget: boolean; highlighted: boolean }>()
const emit = defineEmits<{ open: [reply: boolean]; follow: []; remove: [id: number] }>()
const actor = computed(() => props.notice.actor)
const reply = computed(() => props.notice.reply)
const isFollow = computed(() => props.notice.type === 'USER_FOLLOWED')
const automatic = computed(() => props.notice.type === 'CONFIRMATION_TIMEOUT_COMPLETED')
const isTask = computed(() => ['TASK', 'DISPUTE'].includes(props.notice.relatedType ?? ''))
const icon = computed(() => automatic.value ? CircleCheckBig : isTask.value ? ClipboardList : Bell)

function hasSelection() {
  return window.getSelection()?.type === 'Range'
}

const activity: Partial<Record<NonNullable<Notice['type']>, string>> = {
  USER_FOLLOWED: '关注了你',
  REPLY_PINNED: '置顶了你的评论',
  APPLICATION_CREATED: '申请了你的任务',
  APPLICATION_ACCEPTED: '选中了你的申请',
  APPLICATION_REJECTED: '这次没有选中你的申请',
  DIRECT_ACCEPTED: '接下了你的任务',
  PROOF_SUBMITTED: '已提交完成说明，请验收',
  COMPLETION_CONFIRMED: '已验收，任务完成',
  COMPLETION_REJECTED: '退回了你的提交，请修改后补交',
  DELIVERY_EXTENDED: '延长了交付期限',
  DISPUTE_OPENED: '申请了平台介入',
  NEGOTIATION_REQUESTED: '申请取消任务',
  NEGOTIATION_ACCEPTED: '同意了你的申请，任务已取消',
  NEGOTIATION_REJECTED: '拒绝了你的取消申请',
  NEGOTIATION_WITHDRAWN: '撤回了取消申请',
  REVIEW_RECEIVED: '评价了这次合作'
}
const reviewAction = computed(() => {
  const { type, content, actor } = props.notice
  if (type === 'REVIEW_RECEIVED' && actor && content?.startsWith('对方给出了')) {
    return content.replace(/^对方给出了/, '给了你')
  }
  return undefined
})
const action = computed(() => {
  if (reviewAction.value) return reviewAction.value
  if (props.notice.type === 'POST_REPLY') {
    if (!reply.value) return
    return reply.value.parentId ? '回复了你的评论' : '评论了你的帖子'
  }
  return props.notice.type && activity[props.notice.type]
})
const title = computed(() => notificationTitle(props.notice))
const body = computed(() => {
  const { type, subjectTitle, content, title } = props.notice
  if (automatic.value) return '提交满 48 小时，系统已自动验收。'
  if (reply.value) return reply.value.content
  if (actor.value && (isFollow.value || reviewAction.value && !subjectTitle)) return ''
  if (isTask.value && type !== 'CONTENT_REVIEWED' && (type !== 'REVIEW_RECEIVED' || reviewAction.value) && subjectTitle) return subjectTitle
  return content === title ? '' : content
})
const source = computed(() => {
  if (reply.value?.parentId) return reply.value.parentContent ? '我：' + reply.value.parentContent : '原评论已不可见'
  if (props.notice.subjectTitle !== body.value && !automatic.value) return props.notice.subjectTitle
  return ''
})
const linkLabel = computed(() => {
  if (props.notice.type === 'CONTENT_REVIEWED') return '查看审核结果'
  switch (props.notice.relatedType) {
    case 'POST': return '查看讨论'
    case 'TASK': return props.notice.type === 'APPLICATION_CREATED' ? '查看申请人' : '查看任务'
    case 'DISPUTE': return props.notice.type === 'DISPUTE_RESOLVED' ? '查看处理结果' : '查看处理进度'
    case 'VERIFICATION': return '查看审核结果'
    case 'REPORT': return '查看处理结果'
    default: return '查看详情'
  }
})
</script>

<template>
  <article
    class="notice-line" :class="{ highlighted, compact: isFollow, actionable: hasTarget || highlighted }"
    @click="!busy && (hasTarget || highlighted) && !hasSelection() && emit('open', false)"
  >
    <ChatAvatar v-if="actor" :user-id="actor.id" :name="actor.nickname" :src="actor.avatarUrl" />
    <span v-else class="event-icon"><component :is="icon" :size="21" aria-hidden="true" /></span>
    <div class="notice-main">
      <button
        type="button" class="notice-heading" :disabled="busy || (!hasTarget && !highlighted)"
        @click.stop="emit('open', false)"
      >
        <template v-if="actor && action">
          <strong>{{ actor.nickname }}</strong> <span>{{ action }}</span>
        </template>
        <strong v-else>{{ title }}</strong>
      </button>
      <p v-if="body" class="notice-body" :class="{ hint: automatic, preview: !!reply }">{{ body }}</p>
      <p v-if="source" class="notice-source">
        <MessageSquare v-if="reply?.parentId" :size="13" />
        <ClipboardList v-else-if="isTask" :size="13" />
        <FileText v-else :size="13" />
        <span>{{ source }}</span>
      </p>
      <div class="notice-meta">
        <time :datetime="notice.createdAt" class="tabular">{{ noticeTime(notice.createdAt) }}</time>
        <button v-if="hasTarget && !isFollow" type="button" :disabled="busy" @click.stop="emit('open', !!reply?.canReply)">
          <template v-if="reply?.canReply"><Reply :size="14" />回复</template>
          <template v-else><ArrowUpRight :size="14" />{{ linkLabel }}</template>
        </button>
        <AskAgent :label="notice.title" :reference="{ type: 'notification', notificationId: notice.id }" />
        <el-dropdown v-if="notice.id" :persistent="false" trigger="click" placement="bottom-start">
          <button type="button" aria-label="更多操作" @click.stop><MoreHorizontal :size="17" /></button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item :disabled="busy" @click="emit('remove', notice.id!)">
                <Trash2 :size="15" />删除通知
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>
    <template v-if="isFollow && actor">
      <span v-if="actor.following" class="relation">
        <ArrowRightLeft v-if="actor.followsYou" :size="13" />{{ actor.followsYou ? '互相关注' : '已关注' }}
      </span>
      <button v-else-if="actor.canFollow" class="follow" type="button" :disabled="busy" @click.stop="emit('follow')">
        <Plus :size="14" />{{ actor.followsYou ? '回关' : '关注' }}
      </button>
    </template>
    <BusinessImage
      v-else-if="reply?.thumbnailUrl" class="thumbnail" :src="reply.thumbnailUrl" :preview="false" direct alt="原帖配图"
    />
  </article>
</template>

<style scoped>
.notice-line {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 15px;
  padding: 19px 0;
  --chat-avatar-size: 42px;
}
.notice-line + .notice-line::before {
  content: '';
  position: absolute;
  inset: 0 0 auto calc(var(--chat-avatar-size) + 15px);
  border-top: 1px solid var(--color-divider);
}
.highlighted::after {
  content: '';
  position: absolute;
  top: 37px;
  left: -17px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--color-brand);
}
.event-icon {
  display: grid;
  place-items: center;
  flex: none;
  width: var(--chat-avatar-size);
  height: var(--chat-avatar-size);
  border-radius: 50%;
  background: var(--color-brand-soft);
  color: var(--color-brand);
}
.notice-main { flex: 1; min-width: 0; overflow-wrap: anywhere; }
button { border: 0; padding: 0; background: none; color: inherit; font: inherit; }
.notice-heading { font-size: .94rem; line-height: 1.5; text-align: left; overflow-wrap: anywhere; }
.notice-heading strong { font-weight: 650; }
.notice-heading span { color: var(--color-text-secondary); font-size: .88rem; }
.actionable { cursor: pointer; }
.notice-heading:hover strong, .notice-meta button:hover { color: var(--color-brand); }
.notice-heading:disabled { cursor: default; opacity: 1; }
.notice-body {
  margin: 5px 0 0;
  max-width: 52em;
  font-size: .91rem;
  line-height: 1.62;
  white-space: pre-line;
}
.notice-body.preview {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
}
.notice-body.hint { color: var(--color-text-secondary); font-size: .85rem; }
.notice-source, .notice-meta, .notice-meta button, .follow, .relation {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: .81rem;
  line-height: 20px;
  color: var(--color-text-muted);
}
.notice-source { margin: 6px 0 0; }
.notice-source svg { flex: none; }
.notice-source span { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.notice-meta { flex-wrap: wrap; gap: 4px 18px; margin-top: 7px; font-size: .78rem; }
.notice-meta button { min-height: 24px; padding-inline: 3px; color: var(--color-text-secondary); }
.compact .notice-meta { margin-top: 2px; }
.follow, .relation { flex: none; align-self: center; }
.follow { color: var(--color-brand); border: 1px solid var(--color-brand-border); padding: 5px 13px; border-radius: 7px; }
.follow:hover { background: var(--color-brand-soft); }
.thumbnail { align-self: center; width: 76px; height: 64px; border: 1px solid var(--color-divider); border-radius: 5px; }
@media (max-width: 780px) {
  .notice-line { --chat-avatar-size: 34px; gap: 10px; padding-block: 15px; }
  .notice-line + .notice-line::before { left: 44px; }
  .highlighted::after { width: 6px; height: 6px; top: 29px; left: -11px; }
  .notice-meta { gap: 3px 10px; }
  .follow { padding: 4px 9px; }
  .thumbnail { width: 52px; height: 48px; }
}
</style>
