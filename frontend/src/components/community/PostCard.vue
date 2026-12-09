<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { MessageSquare, Share2, ThumbsUp } from '@lucide/vue'
import { getPostDetail } from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { postStatuses } from '@/constants/community'

type PostCardData = Pick<Schema<'PostView'>, 'id' | 'title' | 'authorName' | 'authorAvatarUrl' | 'createdAt' |
  'content' | 'tags' | 'status' | 'replyCount' | 'likeCount'>

const props = withDefaults(defineProps<{
  post: PostCardData
  showStatus?: boolean
  activeTag?: string
}>(), { showStatus: true })
defineEmits<{ topic: [tag: string] }>()

const visibleAnchor = ref<HTMLElement>()
const { data: detail, load } = useRequest<Schema<'PostDetailView'>>()
const images = computed(() => (detail.value?.images ?? []).filter(file => file.fileUrl).slice(0, 3))
const avatarUrl = computed(() => props.post.authorAvatarUrl ?? detail.value?.post?.authorAvatarUrl)
const replies = computed(() => props.post.replyCount ?? detail.value?.post?.replyCount ?? 0)
const likes = computed(() => props.post.likeCount ?? detail.value?.post?.likeCount ?? 0)

watch([visibleAnchor, () => props.post.id], ([element, id], _, cleanup) => {
  detail.value = undefined
  if (!element || !id) return
  if (typeof IntersectionObserver === 'undefined') {
    void load(() => getPostDetail(id))
    return
  }
  const observer = new IntersectionObserver(entries => {
    if (!entries.some(entry => entry.isIntersecting)) return
    observer.disconnect()
    void load(() => getPostDetail(id))
  }, { rootMargin: '160px 0px' })
  observer.observe(element)
  cleanup(() => observer.disconnect())
}, { flush: 'post' })
</script>

<template>
  <article ref="visibleAnchor" class="paper-surface post-card">
    <div class="post-card__main">
      <header class="post-card__head">
        <UserAvatar :src="avatarUrl" :name="post.authorName" size="md" />
        <div class="post-card__author">
          <div class="post-card__name-row">
            <strong>{{ post.authorName || '同学' }}</strong>
            <DisplayLabel v-if="showStatus && post.status && post.status !== 'PUBLISHED'" :value="post.status" :labels="postStatuses" />
          </div>
          <time v-if="post.createdAt" :datetime="post.createdAt" :title="formatDateTime(post.createdAt)">
            {{ formatRelativeTime(post.createdAt) }}
          </time>
        </div>
      </header>

      <div class="post-card__body">
        <h2 class="post-card__title">
          <router-link v-if="post.id" class="card-link" :to="{ name: 'post-detail', params: { postId: post.id } }">
            {{ post.title || '查看帖子' }}
          </router-link>
          <template v-else>{{ post.title }}</template>
        </h2>

        <div v-if="post.tags?.length" class="post-card__topics">
          <button
            v-for="tag in post.tags"
            :key="tag"
            type="button"
            class="topic-link card-control"
            :aria-pressed="activeTag === tag"
            @click="$emit('topic', tag)"
          >
            #{{ tag }}#
          </button>
        </div>

        <p v-if="post.content" class="post-card__content">{{ post.content }}</p>

        <div v-if="images.length" class="post-card__media" :class="`post-card__media--${images.length}`">
          <BusinessImage
            v-for="image in images"
            :key="image.id"
            :src="image.fileUrl"
            :alt="image.fileName || '帖子配图'"
            :preview="false"
            :fit="images.length === 1 ? 'contain' : 'cover'"
            class="post-card__img"
            :class="{ 'post-card__img--single': images.length === 1 }"
          />
        </div>

        <div v-if="$slots.default" class="card-control post-card__extra">
          <slot />
        </div>

        <footer class="post-card__foot">
          <span class="post-card__stat tabular">
            <MessageSquare :size="15" aria-hidden="true" />
            <span>{{ replies > 0 ? replies : '回复' }}</span>
          </span>
          <span class="post-card__stat tabular">
            <ThumbsUp :size="15" aria-hidden="true" />
            <span>{{ likes > 0 ? likes : '赞' }}</span>
          </span>
          <span class="post-card__stat post-card__stat--detail">
            <Share2 :size="14" aria-hidden="true" />
            <span>查看详情</span>
          </span>
        </footer>
      </div>
    </div>
  </article>
</template>

<style scoped>
.post-card {
  position: relative;
  overflow: hidden;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.post-card:hover {
  border-color: var(--color-brand-border);
  box-shadow: var(--shadow-card-hover);
}

.post-card__main {
  padding: 16px 20px 14px;
}

.post-card__head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.post-card__author {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.post-card__name-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.post-card__name-row strong {
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
  line-height: 1.3;
}

.post-card__author time {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.2;
}

.post-card__body {
  margin-top: 10px;
  padding-left: 52px;
  display: grid;
  gap: 8px;
}

.post-card__title {
  margin: 0;
  font-size: 1.0625rem;
  font-weight: 700;
  line-height: 1.42;
  letter-spacing: -0.01em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.post-card:hover .post-card__title a {
  color: var(--color-brand);
}

.post-card__topics {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 10px;
}

.post-card__content {
  margin: 0;
  font-size: var(--font-size-base);
  line-height: 1.65;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.post-card__media {
  display: grid;
  gap: 8px;
  margin-top: 4px;
}

.post-card__media--1 {
  grid-template-columns: minmax(0, 420px);
}

.post-card__media--2 {
  grid-template-columns: repeat(2, minmax(0, 210px));
}

.post-card__media--3 {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.post-card__img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}

.post-card__img--single {
  aspect-ratio: auto;
  max-height: 268px;
}

.post-card__extra {
  margin-top: 4px;
}

.post-card__foot {
  display: flex;
  align-items: center;
  gap: 24px;
  padding-top: 6px;
}

.post-card__stat {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.post-card__stat--detail {
  margin-left: auto;
}

.post-card:hover .post-card__stat--detail {
  color: var(--color-brand);
}

@media (max-width: 600px) {
  .post-card__main {
    padding: 14px 15px 12px;
  }
  .post-card__body {
    padding-left: 0;
  }
}
</style>
