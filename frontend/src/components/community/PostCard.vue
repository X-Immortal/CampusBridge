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
  <article class="post-row">
    <div class="post-row__top">
      <div class="actions">
        <DisplayLabel :value="post.category" :labels="postCategories" :dot="false" />
        <DisplayLabel v-if="post.status && post.status !== 'PUBLISHED'" :value="post.status" :labels="postStatuses" />
      </div>
      <div class="post-row__stats tabular">
        <span class="stat-item">
          <MessageSquare :size="13" aria-hidden="true" />
          {{ post.replyCount ?? 0 }}
        </span>
        <span class="stat-item">
          <ThumbsUp :size="13" aria-hidden="true" />
          {{ post.likeCount ?? 0 }}
        </span>
      </div>
    </div>

    <h2 class="post-row__title">
      <router-link v-if="post.id" class="link-title stretched-link" :to="{ name: 'post-detail', params: { postId: post.id } }">
        {{ post.title }}
      </router-link>
      <span v-else>{{ post.title }}</span>
    </h2>

    <p v-if="post.content" class="preserve-lines post-excerpt">{{ post.content }}</p>

    <div class="post-row__foot">
      <div class="post-row__author">
        <UserAvatar :name="post.authorName" size="xs" />
        <span>{{ post.authorName || '同学' }}</span>
      </div>
      <time
        v-if="post.createdAt"
        :datetime="post.createdAt"
        :title="formatDateTime(post.createdAt)"
        class="post-row__time tabular"
      >
        {{ formatRelativeTime(post.createdAt) }}
      </time>
    </div>

    <div v-if="$slots.default" class="post-row__extra">
      <slot />
    </div>
  </article>
</template>

<style scoped>
.post-row {
  position: relative;
  display: grid;
  gap: 10px;
  padding: 18px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}

.post-row:hover {
  border-color: var(--color-brand);
  box-shadow: var(--shadow-card-hover);
}

.post-row__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.post-row__stats {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.stat-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.post-row__title {
  margin: 0;
  font-size: var(--font-size-lg);
  line-height: 1.4;
}

.stretched-link::after {
  content: "";
  position: absolute;
  inset: 0;
  z-index: 1;
}

.post-excerpt {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.65;
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.post-row__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.post-row__author {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-secondary);
}

.post-row__time {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.post-row__extra {
  position: relative;
  z-index: 2;
  padding-top: 4px;
}
</style>
