<script setup lang="ts">
import { computed } from 'vue'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { taskCategories } from '@/constants/task'
import { contentArt } from '@/composables/contentArt'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import TaskReward from '@/components/task/TaskReward.vue'

/** 发现页的头条：最新一条内容放大处理，作为整页的落脚点，不再在下方时间线里重复。 */
const props = defineProps<{ item: Schema<'ContentItemView'> }>()

const isTask = computed(() => props.item.itemType === 'TASK')
const art = computed(() => contentArt(props.item))
const title = computed(() => props.item.title?.trim() || (isTask.value ? '查看任务' : '无标题帖子'))
const excerpt = computed(() => props.item.summary?.replace(/\s+/g, ' ').trim() ?? '')
const tags = computed(() => (props.item.tags ?? []).slice(0, 3))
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
  <article class="lead">
    <div class="lead__text">
    <p class="lead__kicker">
      <span>{{ isTask ? '最新求助' : '最新讨论' }}</span>
      <time v-if="item.createdAt" :datetime="item.createdAt">{{ formatRelativeTime(item.createdAt) }}</time>
    </p>

    <h2 class="lead__title">
      <router-link v-if="destination" class="card-link" :to="destination">{{ title }}</router-link>
      <template v-else>{{ title }}</template>
      <TaskReward
        v-if="isTask"
        class="lead__reward"
        :type="item.rewardType"
        :amount="item.rewardAmount"
        :description="item.rewardDescription"
      />
    </h2>

    <p v-if="excerpt" class="lead__excerpt">{{ excerpt }}</p>

    <p class="lead__meta">
      <router-link
        v-if="item.authorId"
        class="lead__author card-control"
        :to="{ name: 'user-profile', params: { userId: item.authorId } }"
      >
        <UserAvatar :name="item.authorName" size="xs" />
        <span>{{ item.authorName || '同学' }}</span>
      </router-link>
      <span v-else class="lead__author">
        <UserAvatar :name="item.authorName" size="xs" />
        <span>{{ item.authorName || '同学' }}</span>
      </span>
      <span v-if="isTask && categoryLabel">{{ categoryLabel }}</span>
      <span v-for="tag in tags" :key="tag" class="lead__tag">#{{ tag }}</span>
    </p>
    </div>

    <div class="lead__cover">
      <img :src="art" alt="" decoding="async" />
    </div>
  </article>
</template>

<style scoped>
.lead {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  align-items: stretch;
  gap: 28px;
  padding: 4px 12px 24px;
  border-bottom: 1px solid var(--color-border-soft);
}

.lead__text {
  display: grid;
  align-content: center;
  gap: 0;
  min-width: 0;
}

.lead__cover {
  overflow: hidden;
  border-radius: 14px;
  aspect-ratio: 16 / 9;
  align-self: center;
}

.lead__cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.lead__kicker {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 0 0 8px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--color-text-muted);
}

.lead__kicker span {
  color: var(--color-brand);
}

.lead__title {
  display: flex;
  align-items: baseline;
  gap: 20px;
  margin: 0;
  font-size: 1.55rem;
  font-weight: 700;
  line-height: 1.32;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.lead__title > a {
  min-width: 0;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  transition: color var(--transition-fast);
}

.lead:hover .lead__title > a {
  color: var(--color-brand);
}

.lead__reward {
  flex-shrink: 0;
  margin-left: auto;
}

.lead__reward :deep(strong) {
  font-size: 1.5rem;
}

.lead__excerpt {
  max-width: 66ch;
  margin: 10px 0 0;
  font-size: 0.98rem;
  line-height: 1.72;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.lead__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 12px;
  margin: 12px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.lead__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  transition: color var(--transition-fast);
}

a.lead__author:hover {
  color: var(--color-brand);
}

.lead__tag {
  color: var(--color-text-muted);
}

@media (max-width: 700px) {
  .lead {
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
    padding: 2px 10px 18px;
  }

  .lead__cover {
    order: -1;
  }

  .lead__title {
    font-size: 1.3rem;
  }

  .lead__excerpt {
    -webkit-line-clamp: 3;
    font-size: var(--font-size-sm);
  }
}
</style>
