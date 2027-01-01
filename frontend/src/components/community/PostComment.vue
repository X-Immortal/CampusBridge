<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, ref } from 'vue'
import { MoreHorizontal, Pin, ThumbsUp } from '@lucide/vue'
import type { Schema } from '@/api/types'
import ReportButton from '@/components/report/ReportButton.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { formatDateTime, formatShortDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import PostCommentComposer from './PostCommentComposer.vue'

type Reply = Schema<'ReplyView'>
const props = defineProps<{
  row: Reply
  post: Schema<'PostView'>
  pinned?: boolean
  draft?: string
  busy: boolean
}>()
const emit = defineEmits<{
  like: [row: Reply]
  pin: [row: Reply]
  remove: [row: Reply]
  edit: [row: Reply, text: string]
  submit: [row: Reply]
}>()
const activeId = defineModel<number>('activeId')
const report = ref<InstanceType<typeof ReportButton>>()
const session = useSessionStore()
const interactive = computed(() => ['PUBLISHED', 'CLOSED'].includes(props.post.status ?? ''))
const canPin = computed(() => !props.row.rootReplyId && !!session.identity && session.identity.id === props.post.authorId)
const mine = computed(() => !!session.identity && session.identity.id === props.row.authorId)
const replying = computed(() => !!props.row.id && activeId.value === props.row.id)
const name = computed(() => props.row.authorName || '同学')
</script>

<template>
  <article :id="`reply-${row.id}`" class="comment" :class="{ 'is-child': row.rootReplyId }">
    <header class="byline">
      <UserAvatar :src="row.authorAvatarUrl" :name="name" size="xs" />
      <BrowseLink v-if="row.authorId" class="link-title" :to="{ name: 'user-profile', params: { userId: row.authorId } }">
        {{ name }}
      </BrowseLink>
      <strong v-else>{{ name }}</strong>
      <span v-if="row.authorId === post.authorId" class="cb-badge cb-badge--neutral">楼主</span>
      <span v-if="pinned" class="cb-badge cb-badge--brand">
        <Pin :size="12" aria-hidden="true" />作者置顶
      </span>
      <span v-if="row.parentAuthorName && row.parentReplyId !== row.rootReplyId" class="recipient">回复 @{{ row.parentAuthorName }}</span>
    </header>
    <p class="preserve-lines">{{ row.content }}</p>
    <div class="actions">
      <time v-if="row.createdAt" :datetime="row.createdAt" :data-tip="formatDateTime(row.createdAt)" class="tabular">
        {{ formatShortDateTime(row.createdAt) }}
      </time>
      <template v-if="interactive">
        <button
          type="button" class="action tabular" :aria-pressed="!!row.likedByCurrentUser"
          :aria-label="`${row.likedByCurrentUser ? '取消点赞' : '点赞'}，当前 ${row.likeCount ?? 0}`"
          :disabled="busy" @click="emit('like', row)"
        >
          <ThumbsUp :size="14" :fill="row.likedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
          {{ row.likeCount || '赞' }}
        </button>
        <button
          v-if="session.identity && post.status === 'PUBLISHED'"
          type="button" class="action" :aria-expanded="replying" :disabled="busy"
          @click="activeId = replying ? undefined : row.id"
        >回复</button>
        <AskAgent :label="row.content" :reference="{ type: 'reply', postId: post.id, replyId: row.id }" />
        <el-dropdown trigger="click" placement="bottom-end">
          <button type="button" class="action" :disabled="busy" :aria-label="row.rootReplyId ? '回复操作' : '评论操作'">
            <MoreHorizontal :size="16" aria-hidden="true" />
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-if="canPin" @click="emit('pin', row)">{{ pinned ? '取消置顶' : '置顶' }}</el-dropdown-item>
              <el-dropdown-item v-if="mine" @click="emit('remove', row)">删除</el-dropdown-item>
              <el-dropdown-item v-else @click="report?.open()">举报</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <ReportButton v-if="!mine" ref="report" target-type="REPLY" :is-reply="!!row.rootReplyId" :target-id="row.id" :summary="name + ' · ' + row.content" hide-trigger />
      </template>
    </div>
    <PostCommentComposer
      v-if="replying && post.status === 'PUBLISHED' && session.identity"
      :model-value="draft" class="inline-composer" :reply-to="name" expanded :busy="busy"
      @update:model-value="emit('edit', row, $event)" @close="activeId = undefined" @submit="emit('submit', row)"
    />
  </article>
</template>

<style scoped>
.comment {
  scroll-margin-block: var(--header-offset) 16px;
  overflow-wrap: anywhere;
}

.byline,
.actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 8px;
}

.byline .user-avatar {
  width: 24px;
  height: 24px;
}

.byline .link-title {
  font-size: var(--font-size-base);
  font-weight: 650;
}

.recipient,
.actions {
  color: var(--color-text-muted);
  font-size: 0.8125rem;
}

p,
.actions,
.inline-composer {
  margin-inline-start: 32px;
}

p {
  margin-block: 5px 2px;
  line-height: 1.65;
}

.is-child p {
  color: var(--color-text-secondary);
  font-size: 0.875rem;
}

.is-child :deep(.user-avatar__fallback),
.is-child .cb-badge--neutral {
  background: var(--color-surface);
}

.action {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 26px;
  padding: 2px 6px;
  background: transparent;
  border: 0;
  border-radius: var(--radius-sm);
  color: var(--color-text-muted);
  font-size: inherit;
}

.action:is(:hover, [aria-pressed="true"], [aria-expanded="true"]) {
  color: var(--color-brand);
}

.inline-composer {
  margin-block: 8px 12px;
}

@media (max-width: 600px) {
  .comment:not(.is-child) :is(p, .actions),
  .inline-composer {
    margin-inline-start: 0;
  }
}

@media (pointer: coarse) {
  .action {
    min-width: 44px;
    min-height: 44px;
    justify-content: center;
  }
}
</style>
