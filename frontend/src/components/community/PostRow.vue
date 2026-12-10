<script setup lang="ts">
import { computed } from 'vue'
import { MessageSquare, Pin, ThumbsUp } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { postStatuses } from '@/constants/community'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

type PostRowData = Pick<Schema<'PostView'>, 'id' | 'authorId' | 'title' | 'authorName' | 'authorAvatarUrl' |
  'createdAt' | 'content' | 'tags' | 'status' | 'replyCount' | 'likeCount' | 'pinnedReplyId' |
  'coverUrl' | 'imageCount'>

const props = withDefaults(defineProps<{
  post: PostRowData
  activeTag?: string
  showStatus?: boolean
}>(), { showStatus: false })

defineEmits<{ topic: [tag: string] }>()

const title = computed(() => props.post.title?.trim() || '无标题帖子')
const excerpt = computed(() => props.post.content?.replace(/\s+/g, ' ').trim() ?? '')
const tags = computed(() => (props.post.tags ?? []).slice(0, 2))
const pinned = computed(() => Boolean(props.post.pinnedReplyId))
const imageCount = computed(() => props.post.imageCount ?? 0)
const statusLabel = computed(() => {
  const value = props.post.status
  return props.showStatus && value && value !== 'PUBLISHED' ? postStatuses[value] : undefined
})
</script>

<template>
  <article class="post-row">
    <div class="post-row__main">
      <h3 class="post-row__title">
        <router-link v-if="post.id" class="card-link" :to="{ name: 'post-detail', params: { postId: post.id } }">
          {{ title }}
        </router-link>
        <template v-else>{{ title }}</template>
        <Pin v-if="pinned" :size="13" class="post-row__pin" aria-label="有置顶回复" />
      </h3>

      <p v-if="excerpt" class="post-row__excerpt">{{ excerpt }}</p>

      <p class="post-row__meta">
        <router-link
          v-if="post.authorId"
          class="post-row__author card-control"
          :to="{ name: 'user-profile', params: { userId: post.authorId } }"
        >
          <UserAvatar :name="post.authorName" size="xs" />
          <span class="post-row__author-name">{{ post.authorName || '同学' }}</span>
        </router-link>
        <span v-else class="post-row__author">
          <UserAvatar :name="post.authorName" size="xs" />
          <span class="post-row__author-name">{{ post.authorName || '同学' }}</span>
        </span>

        <button
          v-for="item in tags"
          :key="item"
          type="button"
          class="post-row__tag card-control"
          :aria-pressed="activeTag === item"
          @click="$emit('topic', item)"
        >
          #{{ item }}
        </button>

        <span class="post-row__time">{{ formatRelativeTime(post.createdAt) }}</span>
        <span v-if="statusLabel" class="post-row__status">{{ statusLabel }}</span>
      </p>
    </div>

    <figure v-if="post.coverUrl" class="post-row__cover" :class="{ 'has-many': imageCount > 1 }">
      <BusinessImage
        :src="post.coverUrl"
        :alt="`${title}的配图`"
        :preview="false"
        direct
        class="post-row__cover-img"
      />
      <figcaption v-if="imageCount > 1" class="post-row__cover-count tabular">{{ imageCount }} 图</figcaption>
    </figure>

    <div class="post-row__counts">
      <span v-if="post.replyCount" class="post-row__count" :title="`${post.replyCount} 条回复`">
        <MessageSquare :size="12" aria-hidden="true" />
        <span class="tabular">{{ post.replyCount }}</span>
      </span>
      <span v-if="post.likeCount" class="post-row__count" :title="`${post.likeCount} 人赞同`">
        <ThumbsUp :size="12" aria-hidden="true" />
        <span class="tabular">{{ post.likeCount }}</span>
      </span>
    </div>
  </article>
</template>

<style scoped>
.post-row {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto 48px;
  align-items: center;
  gap: 16px;
  padding: 14px 12px;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast);
}

.post-row:hover {
  background: var(--color-surface-hover);
}

.post-row__main {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.post-row__title {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin: 0;
  font-size: 1.02rem;
  font-weight: 650;
  line-height: 1.42;
  letter-spacing: -0.012em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.post-row__title a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  transition: color var(--transition-fast);
}

.post-row:hover .post-row__title a {
  color: var(--color-brand);
}

.post-row__pin {
  flex-shrink: 0;
  color: var(--color-text-muted);
  transform: translateY(1px);
}

.post-row__excerpt {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.55;
  color: var(--color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post-row__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
  margin: 1px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.post-row__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 140px;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.post-row__author-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

a.post-row__author:hover {
  color: var(--color-brand);
}

.post-row__tag {
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-text-muted);
  font-size: inherit;
  transition: color var(--transition-fast);
}

.post-row__tag:hover,
.post-row__tag[aria-pressed='true'] {
  color: var(--color-brand);
}

.post-row__time {
  font-variant-numeric: tabular-nums;
}

.post-row__status {
  padding: 0 6px;
  border-radius: var(--radius-pill);
  background: var(--color-surface-subtle);
  color: var(--color-text-secondary);
  font-weight: 600;
}

.post-row__cover {
  position: relative;
  width: 120px;
  height: 80px;
  margin: 0;
  border-radius: var(--radius-control);
  overflow: hidden;
  background: var(--color-surface-subtle);
  box-shadow: inset 0 0 0 1px var(--color-border);
}

.post-row__cover-img {
  width: 100%;
  height: 100%;
}

.post-row__cover-count {
  position: absolute;
  right: 4px;
  bottom: 4px;
  padding: 1px 5px;
  border-radius: var(--radius-pill);
  background: rgb(0 0 0 / 0.56);
  color: #fff;
  font-size: 0.68rem;
  line-height: 1.5;
}

.post-row__counts {
  display: grid;
  justify-items: end;
  gap: 3px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.post-row__count {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 700px) {
  .post-row {
    grid-template-columns: minmax(0, 1fr) auto 48px;
    gap: 6px 10px;
    padding: 13px 10px;
  }

  .post-row__cover {
    width: 88px;
    height: 64px;
  }

  .post-row__main {
    grid-column: 1 / -1;
    grid-row: 1;
  }

  .post-row__cover {
    grid-column: 1;
    grid-row: 2;
    justify-self: start;
  }

  .post-row__counts {
    grid-column: 3;
    grid-row: 2;
  }

  .post-row__cover {
  position: relative;
  width: 120px;
  height: 80px;
  margin: 0;
  border-radius: var(--radius-control);
  overflow: hidden;
  background: var(--color-surface-subtle);
  box-shadow: inset 0 0 0 1px var(--color-border);
}

.post-row__cover-img {
  width: 100%;
  height: 100%;
}

.post-row__cover-count {
  position: absolute;
  right: 4px;
  bottom: 4px;
  padding: 1px 5px;
  border-radius: var(--radius-pill);
  background: rgb(0 0 0 / 0.56);
  color: #fff;
  font-size: 0.68rem;
  line-height: 1.5;
}

.post-row__counts {
    grid-template-columns: auto auto;
    align-items: center;
    gap: 8px;
  }

  .post-row__author {
    max-width: 110px;
  }
}
</style>
