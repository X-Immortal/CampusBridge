<script setup lang="ts">
import type { Schema } from '@/api/types'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import { postCategories, postStatuses } from '@/constants/community'

defineProps<{ post: Schema<'PostView'> }>()
</script>

<template>
  <article class="post-row">
    <div class="post-row__top">
      <div class="actions">
        <DisplayLabel :value="post.category" :labels="postCategories" />
        <DisplayLabel v-if="post.status && post.status !== 'PUBLISHED'" :value="post.status" :labels="postStatuses" />
      </div>
      <span class="mono muted">{{ post.replyCount ?? 0 }} 回复 · {{ post.likeCount ?? 0 }} 赞</span>
    </div>

    <h2 class="post-row__title">
      <router-link v-if="post.id" class="link-title stretched-link" :to="{ name: 'post-detail', params: { postId: post.id } }">
        {{ post.title }}
      </router-link>
      <span v-else>{{ post.title }}</span>
    </h2>

    <p v-if="post.content" class="preserve-lines post-excerpt">{{ post.content }}</p>

    <div class="post-row__foot muted">
      <span>{{ post.authorName || '同学' }}</span>
      <span v-if="post.id" class="mono">#{{ post.id }}</span>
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
  gap: 8px;
  padding: 15px 18px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), background-color var(--transition-fast);
}

.post-row:hover {
  border-color: var(--color-brand);
  box-shadow: 3px 3px 0 var(--color-brand);
  background: var(--color-surface-elevated);
}

.post-row__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.post-row__title {
  margin: 0;
  font-size: var(--font-size-lg);
  line-height: 1.45;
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
  padding-top: 8px;
  border-top: 1px solid var(--color-border-soft);
}

.post-row__extra {
  position: relative;
  z-index: 2;
  padding-top: 4px;
}
</style>
