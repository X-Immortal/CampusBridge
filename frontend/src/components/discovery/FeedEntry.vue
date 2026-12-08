<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import UserAvatar from '@/components/shared/UserAvatar.vue'

defineProps<{
  title?: string
  summary?: string
  author?: string
  createdAt?: string
  destination?: RouteLocationRaw
  badge?: string
}>()
</script>

<template>
  <article class="feed-entry">
    <header class="feed-entry__top">
      <div class="feed-entry__byline">
        <UserAvatar :name="author" size="sm" />
        <strong class="feed-entry__author">{{ author || '同学' }}</strong>
        <time v-if="createdAt" :datetime="createdAt" :title="formatDateTime(createdAt)">{{ formatRelativeTime(createdAt) }}</time>
        <slot name="status" />
      </div>
      <div v-if="badge || $slots.aside" class="feed-entry__aside">
        <span v-if="badge" class="feed-entry__kind">{{ badge }}</span>
        <slot name="aside" />
      </div>
    </header>

    <div class="feed-entry__body">
      <div class="feed-entry__copy">
        <h2>
          <router-link v-if="destination" class="card-link" :to="destination">{{ title || '查看详情' }}</router-link>
          <template v-else>{{ title }}</template>
        </h2>
        <p v-if="summary">{{ summary }}</p>
      </div>
      <slot name="media" />
    </div>

    <div v-if="$slots.footer" class="feed-entry__footer">
      <slot name="footer" />
    </div>

    <div v-if="$slots.default" class="card-control">
      <slot />
    </div>
  </article>
</template>

<style scoped>
.feed-entry {
  position: relative;
  display: grid;
  gap: 10px;
  padding: 18px clamp(16px, 2.2vw, 24px);
  transition: background-color var(--transition-fast);
}

.feed-entry:hover {
  background: var(--color-surface-hover);
}

.feed-entry__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.feed-entry__byline {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.feed-entry__author {
  font-weight: 600;
  color: var(--color-text);
}

.feed-entry__byline time {
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}

.feed-entry__aside {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.feed-entry__kind {
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
}

.feed-entry__body {
  display: flex;
  align-items: flex-start;
  gap: clamp(12px, 2vw, 22px);
}

.feed-entry__copy {
  flex: 1;
  min-width: 0;
}

.feed-entry h2 {
  margin: 0;
  font-size: 1.08rem;
  font-weight: 700;
  line-height: 1.4;
  letter-spacing: -0.01em;
  overflow-wrap: anywhere;
}

.feed-entry:hover h2 a {
  color: var(--color-brand);
}

.feed-entry p {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  margin: 6px 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.feed-entry__footer {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
  min-height: 26px;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}
</style>
