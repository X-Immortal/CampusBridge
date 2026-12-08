<script setup lang="ts">
import { MessageSquare, ThumbsUp } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { postCategories, postStatuses } from '@/constants/community'

defineProps<{ post: Schema<'PostView'> }>()
</script>

<template>
  <article class="paper-list__row post-row">
    <div class="post-row__avatar">
      <UserAvatar :name="post.authorName" size="sm" />
    </div>

    <div class="post-row__main">
      <div class="post-row__headline">
        <router-link v-if="post.id" class="post-row__title stretched-link" :to="{ name: 'post-detail', params: { postId: post.id } }">
          {{ post.title }}
        </router-link>
        <strong v-else class="post-row__title">{{ post.title }}</strong>
        <DisplayLabel v-if="post.status && post.status !== 'PUBLISHED'" :value="post.status" :labels="postStatuses" />
      </div>

      <p v-if="post.content" class="post-row__excerpt">{{ post.content }}</p>

      <div class="post-row__meta tabular">
        <span class="post-row__author">{{ post.authorName || '同学' }}</span>
        <span v-if="post.category" class="meta-sep">·</span>
        <span v-if="post.category">{{ postCategories[post.category] }}</span>
        <span v-if="post.createdAt" class="meta-sep">·</span>
        <time v-if="post.createdAt" :datetime="post.createdAt" :title="formatDateTime(post.createdAt)">
          {{ formatRelativeTime(post.createdAt) }}
        </time>
      </div>

      <div v-if="$slots.default" class="post-row__extra">
        <slot />
      </div>
    </div>

    <div class="post-row__stats tabular">
      <span class="stat-item" title="回复数">
        <MessageSquare :size="13" aria-hidden="true" />
        {{ post.replyCount ?? 0 }}
      </span>
      <span class="stat-item" title="点赞数">
        <ThumbsUp :size="13" aria-hidden="true" />
        {{ post.likeCount ?? 0 }}
      </span>
    </div>
  </article>
</template>

<style scoped>
.post-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: start;
  gap: 12px 14px;
}

.post-row__avatar {
  padding-top: 2px;
}

.post-row__main {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.post-row__headline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.post-row__title {
  font-size: 0.98rem;
  font-weight: 600;
  color: var(--color-text);
  line-height: 1.4;
  transition: color var(--transition-fast);
}

.post-row:hover .post-row__title {
  color: var(--color-brand);
}

.stretched-link::after {
  content: "";
  position: absolute;
  inset: 0;
  z-index: 1;
}

.post-row__excerpt {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.post-row__author {
  color: var(--color-text-secondary);
  font-weight: 500;
}

.meta-sep {
  opacity: 0.55;
}

.post-row__stats {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  padding-top: 3px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  flex-shrink: 0;
}

.stat-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.post-row__extra {
  position: relative;
  z-index: 2;
  padding-top: 6px;
}

@media (max-width: 640px) {
  .post-row {
    grid-template-columns: auto minmax(0, 1fr);
  }

  .post-row__stats {
    grid-column: 2;
    padding-top: 2px;
  }
}
</style>
