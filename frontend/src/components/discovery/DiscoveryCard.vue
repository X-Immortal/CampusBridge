<script setup lang="ts">
import { computed } from 'vue'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { taskCategories } from '@/constants/task'
import { contentArt } from '@/composables/contentArt'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const props = defineProps<{
  item: Schema<'ContentItemView'>
  activeTag?: string
}>()

const emit = defineEmits<{ topic: [tag: string] }>()

const isTask = computed(() => props.item.itemType === 'TASK')
const art = computed(() => contentArt(props.item))
const title = computed(() => props.item.title?.trim() || (isTask.value ? '查看任务' : '无标题帖子'))
const excerpt = computed(() => props.item.summary?.replace(/\s+/g, ' ').trim() ?? '')
const tags = computed(() => (props.item.tags ?? []).slice(0, 2))
const categoryLabel = computed(() => {
  const value = props.item.category
  return value && Object.hasOwn(taskCategories, value)
    ? taskCategories[value as keyof typeof taskCategories]
    : ''
})
const destination = computed(() => props.item.sourceId
  ? isTask.value
    ? { name: 'task-detail', params: { taskId: props.item.sourceId } }
    : { name: 'post-detail', params: { postId: props.item.sourceId } }
  : undefined)
</script>

<template>
  <article class="dcard">
    <div class="dcard__cover">
      <img :src="art" alt="" loading="lazy" decoding="async" />
      <span v-if="isTask" class="dcard__reward">
        <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
      </span>
    </div>

    <div class="dcard__body">
      <p class="dcard__kicker">
        <span v-if="isTask">{{ categoryLabel || '互助任务' }}</span>
        <span v-else-if="tags.length" class="dcard__kicker-tag">#{{ tags[0] }}</span>
        <span v-else>讨论</span>
      </p>

      <h3 class="dcard__title">
        <router-link v-if="destination" class="card-link" :to="destination">{{ title }}</router-link>
        <template v-else>{{ title }}</template>
      </h3>

      <p v-if="excerpt" class="dcard__excerpt">{{ excerpt }}</p>

      <p class="dcard__meta">
        <router-link
          v-if="item.authorId"
          class="dcard__author card-control"
          :to="{ name: 'user-profile', params: { userId: item.authorId } }"
        >
          <UserAvatar :name="item.authorName" size="xs" />
          <span>{{ item.authorName || '同学' }}</span>
        </router-link>
        <span v-else class="dcard__author">
          <UserAvatar :name="item.authorName" size="xs" />
          <span>{{ item.authorName || '同学' }}</span>
        </span>
        <time v-if="item.createdAt" :datetime="item.createdAt">{{ formatRelativeTime(item.createdAt) }}</time>
        <button
          v-for="tag in isTask ? [] : tags.slice(1)"
          :key="tag"
          type="button"
          class="dcard__tag card-control"
          :aria-pressed="activeTag === tag"
          @click="emit('topic', tag)"
        >
          #{{ tag }}
        </button>
      </p>
    </div>
  </article>
</template>

<style scoped>
.dcard {
  position: relative;
  display: flex;
  flex-direction: column;
  min-width: 0;
  border: 1px solid var(--color-border-soft);
  border-radius: 14px;
  background: var(--color-surface);
  overflow: hidden;
  transition: box-shadow var(--transition-base), border-color var(--transition-fast), transform var(--transition-base);
}

.dcard:hover {
  border-color: var(--color-border);
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.dcard__cover {
  position: relative;
  aspect-ratio: 16 / 9;
  background: var(--color-surface-hover);
}

.dcard__cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.dcard__reward {
  position: absolute;
  right: 10px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border-radius: var(--radius-chip);
  background: var(--color-surface);
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.12);
  font-size: var(--font-size-xs);
  z-index: 2;
}

.dcard__reward :deep(.reward-text--paid strong) {
  font-size: 0.95rem;
}

.dcard__reward :deep(.reward-text--free),
.dcard__reward :deep(.reward-text--offline) {
  font-size: var(--font-size-xs);
}

.dcard__body {
  display: grid;
  gap: 6px;
  padding: 12px 14px 14px;
  min-width: 0;
}

.dcard__kicker {
  margin: 0;
  font-size: var(--font-size-xs);
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--color-text-muted);
}

.dcard__kicker-tag {
  color: var(--color-brand);
}

.dcard__title {
  margin: 0;
  font-size: 1.02rem;
  font-weight: 650;
  line-height: 1.45;
  letter-spacing: -0.01em;
  color: var(--color-text);
}

.dcard__title a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  transition: color var(--transition-fast);
}

.dcard:hover .dcard__title a {
  color: var(--color-brand);
}

.dcard__excerpt {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.dcard__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
  margin: 2px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.dcard__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 130px;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.dcard__author span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

a.dcard__author:hover {
  color: var(--color-brand);
}

.dcard__tag {
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-text-muted);
  font-size: inherit;
  transition: color var(--transition-fast);
}

.dcard__tag:hover,
.dcard__tag[aria-pressed='true'] {
  color: var(--color-brand);
}

@media (max-width: 700px) {
  .dcard__cover {
    aspect-ratio: 16 / 10;
  }
}
</style>
