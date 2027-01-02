<script setup lang="ts">
import { useBrowsing } from '@/stores/browsing'
import FeedPostActions from './FeedPostActions.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, inject } from 'vue'
import { Clock, MapPin, Plus } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineStatus, formatRelativeTime } from '@/composables/presentation'
import type { ProfileItem } from '@/composables/profile'
import { postStatuses } from '@/constants/community'
import { searchExcerpt } from '@/composables/discovery'
import { discoveryFollowsKey } from '@/composables/useDiscoveryFollows'
import { taskCategories, matchingModes, taskStatuses } from '@/constants/task'
import { useSessionStore } from '@/stores/session'
import BusinessGallery from '@/components/shared/BusinessGallery.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import SearchText from './SearchText.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const props = defineProps<{
  item: Schema<'ContentItemView'> | ProfileItem
  activeTag?: string
  keyword?: string
  hideAuthor?: boolean
}>()
const emit = defineEmits<{ topic: [tag: string]; unmarked: [] }>()

const session = useSessionStore()
const follows = inject(discoveryFollowsKey, null)
const browsing = useBrowsing()

const task = computed(() => props.item.itemType === 'TASK' ? props.item : undefined)
const author = computed(() => 'authorId' in props.item ? props.item : undefined)
const isTask = computed(() => !!task.value)
const showHeader = computed(() => !props.hideAuthor || isTask.value)
const taskStatus = computed(() => {
  const { itemType, status } = props.item
  return props.hideAuthor && itemType === 'TASK' && status !== 'PUBLISHED' ? status : undefined
})
const postStatus = computed(() => props.item.itemType === 'POST' && props.item.status !== 'OPEN' ? props.item.status : undefined)
const canInteract = computed(() => postStatus.value === 'PUBLISHED' || postStatus.value === 'CLOSED')
const destination = computed(() => props.item.sourceId
  ? isTask.value
    ? { name: 'task-detail', params: { taskId: props.item.sourceId } }
    : { name: 'post-detail', params: { postId: props.item.sourceId } }
  : undefined)
const title = computed(() => props.item.title?.trim() || (isTask.value ? '查看这条求助' : '无标题帖子'))
const body = computed(() => props.item.summary?.replace(/\s+/g, ' ').trim() ?? '')
const excerpt = computed(() => props.keyword ? searchExcerpt(body.value, props.keyword) : body.value)
const intro = computed(() => {
  if (body.value === excerpt.value || !body.value.endsWith(excerpt.value)) return ''
  const length = body.value.length - excerpt.value.length
  return length < 54 ? body.value.slice(0, length) : ''
})
const images = computed(() => ('images' in props.item ? props.item.images : []).slice(0, 9))
const share = computed(() => images.value.length === 1 ? 'single' : images.value.length === 2 ? 'pair' : 'grid')
const categoryLabel = computed(() => {
  const value = task.value?.category
  return value ? taskCategories[value] : '互助任务'
})
const deadline = computed(() => formatDeadlineStatus(task.value?.deadline, Date.now(), !taskStatus.value ? '招募' : ''))
const place = computed(() => [task.value?.campus, task.value?.location].filter(Boolean).join(' · '))
</script>

<template>
  <article class="feed-card">
    <header v-if="showHeader" class="feed-card__head">
      <BrowseLink
        v-if="!hideAuthor && author?.authorId"
        class="feed-card__avatar"
        :to="{ name: 'user-profile', params: { userId: author?.authorId } }"
        :aria-label="`查看 ${author?.authorName || '同学'} 的个人主页`"
      >
        <UserAvatar :src="author?.authorAvatarUrl" :name="author?.authorName" size="md" />
      </BrowseLink>
      <UserAvatar v-else-if="!hideAuthor" :src="author?.authorAvatarUrl" :name="author?.authorName" size="md" />

      <div class="feed-card__byline" :class="{ 'feed-card__byline--inline': hideAuthor }">
        <div class="feed-card__name-row">
          <BrowseLink
            v-if="!hideAuthor && author?.authorId"
            class="feed-card__name"
            :data-tip="author?.authorName"
            :to="{ name: 'user-profile', params: { userId: author?.authorId } }"
          >
            {{ author?.authorName || '同学' }}
          </BrowseLink>
          <strong v-else-if="!hideAuthor" class="feed-card__name">{{ author?.authorName || '同学' }}</strong>
          <span v-if="isTask" class="feed-card__kind">{{ categoryLabel }}</span>
          <button
            v-if="follows && 'viewerFollowsAuthor' in item && author?.authorId && author?.authorId !== session.identity?.id &&
              follows.following(author?.authorId, item.viewerFollowsAuthor) === false"
            type="button"
            class="feed-card__follow"
            :aria-label="`关注${author?.authorName || '这位同学'}`"
            :disabled="follows.pending.has(author?.authorId)"
            @click="browsing.requireLogin() && follows.setFollowing(author?.authorId, true)"
          >
            <Plus :size="14" aria-hidden="true" />关注
          </button>
          <span v-if="taskStatus" class="feed-card__status" :class="{ 'is-open': taskStatus === 'OPEN' }">
            {{ taskStatuses[taskStatus] }}
          </span>
        </div>
        <time v-if="item.createdAt" :datetime="item.createdAt" :data-tip="formatDateTime(item.createdAt)">
          {{ formatRelativeTime(item.createdAt) }}
        </time>
      </div>

      <div v-if="task" class="feed-card__reward">
        <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
      </div>
    </header>

    <h3 class="feed-card__title" :class="{ 'feed-card__title--dated': !showHeader }">
      <BrowseLink v-if="destination" :to="destination"><SearchText :text="title" :keyword="keyword" /></BrowseLink>
      <template v-else>{{ title }}</template>
      <time v-if="!showHeader && item.createdAt" :datetime="item.createdAt" :data-tip="formatDateTime(item.createdAt)">
        {{ formatRelativeTime(item.createdAt) }}
      </time>
    </h3>

    <BrowseLink v-if="body && destination" class="feed-card__body" :to="destination">
      <span v-if="intro" class="feed-card__intro">{{ intro }}</span><SearchText :text="excerpt" :keyword="keyword" />
    </BrowseLink>
    <p v-else-if="body" class="feed-card__body">{{ body }}</p>

    <div v-if="images.length" class="feed-card__media" :class="`feed-card__media--${share}`">
      <BusinessGallery direct :images="images" :alt="(title || '帖子') + '，配图'" />
    </div>

    <p v-if="task" class="feed-card__task-meta">
      <span v-if="task.deadline" class="feed-card__meta-item feed-card__deadline">
        <Clock :size="13" aria-hidden="true" />
        {{ deadline.text }}
      </span>
      <span v-if="place" class="feed-card__meta-item">
        <MapPin :size="13" aria-hidden="true" />
        <SearchText :text="place + (task.deliveryLocation ? ' → ' + task.deliveryLocation : '')" :keyword="keyword" />
      </span>
      <span v-if="task.matchingMode">{{ matchingModes[task.matchingMode] }}</span>
      <span v-if="task.rewardDescription" class="feed-card__meta-note">{{ task.rewardDescription }}</span>
    </p>

    <footer v-if="item.itemType === 'POST'" class="feed-card__foot">
      <FeedPostActions
        v-if="canInteract" :item="item" :active-tag="activeTag"
        @topic="emit('topic', $event)" @unmarked="emit('unmarked')"
      />
      <span v-if="postStatus && postStatus !== 'PUBLISHED'" class="cb-badge cb-badge--neutral">
        {{ postStatuses[postStatus] }}
      </span>
    </footer>
  </article>
</template>

<style scoped>
.feed-card {
  position: relative;
  display: grid;
  gap: 9px;
  padding: 22px 20px 18px;
  border-top: 1px solid var(--color-border-soft);
  min-width: 0;
}

.feed-card:first-child {
  border-top: 0;
  padding-top: 12px;
}

.feed-card:hover {
  background: color-mix(in srgb, var(--color-surface-hover) 55%, transparent);
}

.feed-card__head {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.feed-card__avatar {
  flex-shrink: 0;
  border-radius: var(--radius-avatar);
  transition: opacity var(--transition-fast);
}

.feed-card__avatar:hover {
  opacity: 0.85;
}

.feed-card__byline {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.feed-card__byline--inline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 12px;
}

.feed-card__status {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  white-space: nowrap;
}

.feed-card__status.is-open {
  color: var(--color-success-text);
  font-weight: 600;
}

.feed-card__name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.feed-card__name {
  font-size: var(--font-size-base);
  font-weight: 700;
  line-height: 1.3;
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--transition-fast);
}

a.feed-card__name:hover {
  color: var(--color-brand);
}

.feed-card__follow {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  gap: 2px;
  margin-block: -3px;
  padding: 3px 5px;
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-brand);
  font-size: var(--font-size-sm);
  font-weight: 600;
  line-height: 20px;
  transition: background-color var(--transition-fast);
}

.feed-card__follow:hover:not(:disabled) {
  background: var(--color-brand-soft);
}

.feed-card__follow:disabled { opacity: 0.6; }

.feed-card__kind {
  flex-shrink: 0;
  padding: 1px 7px;
  border-radius: var(--radius-pill);
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-size: 0.7rem;
  font-weight: 650;
  line-height: 1.6;
}

.feed-card__byline time {
  justify-self: start;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.feed-card__reward {
  margin-left: auto;
  flex-shrink: 0;
}

.feed-card__reward :deep(.reward-text--paid strong) {
  font-size: 1.1rem;
}

.feed-card__title--dated {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.feed-card__title time {
  flex: none;
  color: var(--color-text-muted);
  font-size: 12px;
  font-weight: 400;
}

.feed-card__title {
  margin: 0;
  font-size: 1.14rem;
  font-weight: 700;
  line-height: 1.4;
  letter-spacing: -0.012em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.feed-card__title a {
  transition: color var(--transition-fast);
}

.feed-card__title a:hover {
  color: var(--color-brand);
}

.feed-card__body {
  margin: 0;
  font-size: 0.95rem;
  line-height: 1.78;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  user-select: text;
}

.feed-card__body:hover { color: var(--color-text); }

.feed-card__media {
  display: grid;
  gap: 6px;
  margin-top: 4px;
}

.feed-card__media--single {
  grid-template-columns: minmax(0, 440px);
}

.feed-card__media--pair {
  grid-template-columns: repeat(2, minmax(0, 214px));
}

.feed-card__media--grid {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  max-width: 560px;
}

.feed-card__media :deep(.gallery-image) {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: 10px;
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}

.feed-card__media--single :deep(.gallery-image) {
  width: fit-content;
  max-width: 100%;
  aspect-ratio: auto;
}

.feed-card__media--single :deep(.gallery-image img) {
  width: auto;
  height: auto;
  max-width: 100%;
  max-height: 338px;
}

.feed-card__media--single :deep(.gallery-image:has(.el-image__wrapper)) {
  width: 100%;
  aspect-ratio: 12 / 7;
}

.feed-card__task-meta {
  grid-row: 3;
  overflow-wrap: anywhere;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 16px;
  margin: 2px 0 0;
  font-size: 0.84rem;
  color: var(--color-text-muted);
}

.feed-card__meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.feed-card__meta-note {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--color-text-muted);
}

.feed-card__deadline {
  color: var(--color-warning-text);
  font-weight: 500;
}

.feed-card__meta-item svg { flex-shrink: 0; }

.feed-card__foot {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 18px;
  margin-top: 2px;
  padding-top: 6px;
}

@media (max-width: 700px) {
  .feed-card__intro { display: none; }
  .feed-card {
    padding: 18px 4px 14px;
    gap: 8px;
  }

  .feed-card__title {
    font-size: 1.06rem;
  }

  .feed-card__body {
    font-size: var(--font-size-sm);
  }

  .feed-card__media--pair,
  .feed-card__media--grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .feed-card__reward :deep(.reward-text--paid strong) {
    font-size: 1rem;
  }
}

@media (max-width: 360px) {
  .feed-card__head { gap: 8px; }
  .feed-card__name-row { gap: 5px; }
  .feed-card__follow { padding-inline: 2px; }
}
</style>
