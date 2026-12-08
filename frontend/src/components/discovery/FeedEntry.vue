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
}>()
</script>

<template>
  <article class="feed-entry">
    <header class="feed-entry__byline">
      <UserAvatar :name="author" size="xs" />
      <span>{{ author || '同学' }}</span>
      <time v-if="createdAt" :datetime="createdAt" :title="formatDateTime(createdAt)">{{ formatRelativeTime(createdAt) }}</time>
      <slot name="status" />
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
  padding: clamp(16px, 2.1vw, 26px);
}
.feed-entry:hover { background: var(--color-surface-hover); }
.feed-entry__byline, .feed-entry__footer { display: flex; align-items: center; flex-wrap: wrap; gap: 8px 12px; }
.feed-entry__byline { color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.feed-entry__byline time { color: var(--color-text-muted); font-size: var(--font-size-xs); }
.feed-entry__body { display: flex; align-items: flex-start; gap: clamp(12px, 2vw, 24px); }
.feed-entry__copy { flex: 1; min-width: 0; }
.feed-entry h2 { margin: 0; font-size: clamp(1.03rem, 1.45vw, 1.23rem); line-height: 1.4; overflow-wrap: anywhere; }
.feed-entry:hover h2 a { color: var(--color-brand); }
.feed-entry p {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  margin: 5px 0 0;
  color: var(--color-text-secondary);
  line-height: 1.55;
  overflow-wrap: anywhere;
}
.feed-entry__footer { min-height: 30px; color: var(--color-text-muted); font-size: var(--font-size-sm); }
</style>
