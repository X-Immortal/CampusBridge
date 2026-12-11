<script setup lang="ts">
import { computed } from 'vue'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { taskCategories } from '@/constants/task'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import TaskReward from '@/components/task/TaskReward.vue'

/*
 * 发现页把帖子与任务放在同一条流里，所以两者共用一套骨架：
 * 标题始终从同一条左边界开始，金额只在标题行右侧出现，不单独占列。
 * 若把任务金额做成左列，任务行的标题会被整体推后，混排时左边界来回跳动。
 */
const props = defineProps<{
  item: Schema<'ContentItemView'>
  activeTag?: string
}>()

const emit = defineEmits<{ topic: [tag: string] }>()

const isTask = computed(() => props.item.itemType === 'TASK')
const title = computed(() => props.item.title?.trim() || (isTask.value ? '查看任务' : '无标题帖子'))
const excerpt = computed(() => props.item.summary?.replace(/\s+/g, ' ').trim() ?? '')
const tags = computed(() => (props.item.tags ?? []).slice(0, 2))
const categoryLabel = computed(() => {
  const value = props.item.category
  return value && Object.hasOwn(taskCategories, value)
    ? taskCategories[value as keyof typeof taskCategories]
    : ''
})
const destination = computed(() => {
  if (!props.item.sourceId) return undefined
  return isTask.value
    ? { name: 'task-detail', params: { taskId: props.item.sourceId } }
    : { name: 'post-detail', params: { postId: props.item.sourceId } }
})
</script>

<template>
  <article class="feed-row">
    <h3 class="feed-row__title">
      <router-link v-if="destination" class="card-link" :to="destination">{{ title }}</router-link>
      <template v-else>{{ title }}</template>
      <TaskReward
        v-if="isTask"
        class="feed-row__reward"
        :type="item.rewardType"
        :amount="item.rewardAmount"
        :description="item.rewardDescription"
      />
    </h3>

    <p v-if="excerpt" class="feed-row__excerpt">{{ excerpt }}</p>

    <p class="feed-row__meta">
      <router-link
        v-if="item.authorId"
        class="feed-row__author card-control"
        :to="{ name: 'user-profile', params: { userId: item.authorId } }"
      >
        <UserAvatar :name="item.authorName" size="xs" />
        <span class="feed-row__author-name">{{ item.authorName || '同学' }}</span>
      </router-link>
      <span v-else class="feed-row__author">
        <UserAvatar :name="item.authorName" size="xs" />
        <span class="feed-row__author-name">{{ item.authorName || '同学' }}</span>
      </span>

      <span v-if="isTask && categoryLabel" class="feed-row__category">{{ categoryLabel }}</span>
      <button
        v-for="tag in isTask ? [] : tags"
        :key="tag"
        type="button"
        class="feed-row__tag card-control"
        :aria-pressed="activeTag === tag"
        @click="emit('topic', tag)"
      >
        #{{ tag }}
      </button>

      <time v-if="item.createdAt" :datetime="item.createdAt">{{ formatRelativeTime(item.createdAt) }}</time>
    </p>
  </article>
</template>

<style scoped>
.feed-row {
  /* 标题链接用全站 .card-link 的负空间点击层，行本身必须是定位上下文，否则覆盖层会扩到整页 */
  position: relative;
  padding: 14px 12px;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast);
}

.feed-row:hover {
  background: var(--color-surface-hover);
}

.feed-row__title {
  display: flex;
  align-items: baseline;
  gap: 16px;
  margin: 0;
  font-size: 1.02rem;
  font-weight: 650;
  line-height: 1.42;
  letter-spacing: -0.012em;
  color: var(--color-text);
}

.feed-row__title > a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  min-width: 0;
  transition: color var(--transition-fast);
}

.feed-row:hover .feed-row__title > a {
  color: var(--color-brand);
}

.feed-row__reward {
  flex-shrink: 0;
  margin-left: auto;
}

.feed-row__reward :deep(strong) {
  font-size: 1.05rem;
}

.feed-row__excerpt {
  margin: 3px 0 0;
  font-size: var(--font-size-sm);
  line-height: 1.55;
  color: var(--color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.feed-row__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
  margin: 3px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.feed-row__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 140px;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.feed-row__author-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

a.feed-row__author:hover {
  color: var(--color-brand);
}

.feed-row__tag {
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-text-muted);
  font-size: inherit;
  transition: color var(--transition-fast);
}

.feed-row__tag:hover,
.feed-row__tag[aria-pressed='true'] {
  color: var(--color-brand);
}

.feed-row__category {
  color: var(--color-text-muted);
}

@media (max-width: 700px) {
  .feed-row {
    padding: 13px 10px;
  }

  .feed-row__author {
    max-width: 110px;
  }

  .feed-row__reward :deep(strong) {
    font-size: 0.98rem;
  }
}
</style>
