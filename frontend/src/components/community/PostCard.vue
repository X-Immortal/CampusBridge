<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { MessageSquare, ThumbsUp } from '@lucide/vue'
import { getPostDetail } from '@/api/community'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import FeedEntry from '@/components/discovery/FeedEntry.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import { postStatuses } from '@/constants/community'

type PostCardData = Pick<Schema<'PostView'>, 'id' | 'title' | 'authorName' | 'createdAt' |
  'content' | 'tags' | 'status' | 'replyCount' | 'likeCount'>

const props = withDefaults(defineProps<{
  post: PostCardData
  showStatus?: boolean
  activeTag?: string
  badge?: string
}>(), { showStatus: true })
defineEmits<{ topic: [tag: string] }>()
const visibleAnchor = ref<HTMLElement>()
const { data: detail, load } = useRequest<Schema<'PostDetailView'>>()
const thumbnail = computed(() => detail.value?.images?.find(file => file.fileUrl))
const replies = computed(() => props.post.replyCount ?? detail.value?.post?.replyCount)
const likes = computed(() => props.post.likeCount ?? detail.value?.post?.likeCount)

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
  }, { rootMargin: '120px 0px' })
  observer.observe(element)
  cleanup(() => observer.disconnect())
}, { flush: 'post' })
</script>

<template>
  <div ref="visibleAnchor" class="post-feed-card">
    <FeedEntry
      :title="post.title" :summary="post.content" :author="post.authorName" :created-at="post.createdAt"
      :badge="badge"
      :destination="post.id ? { name: 'post-detail', params: { postId: post.id } } : undefined"
    >
      <template v-if="showStatus && post.status && post.status !== 'PUBLISHED'" #status>
        <DisplayLabel :value="post.status" :labels="postStatuses" />
      </template>
      <template v-if="thumbnail" #media>
        <BusinessImage :src="thumbnail.fileUrl" alt="帖子配图" :preview="false" class="post-feed-card__thumbnail" />
      </template>
      <template #footer>
        <span v-if="replies !== undefined" class="post-feed-card__metric">
          <MessageSquare :size="14" aria-hidden="true" /> {{ replies }} <span class="sr-only">条回复</span>
        </span>
        <span v-if="likes !== undefined" class="post-feed-card__metric">
          <ThumbsUp :size="14" aria-hidden="true" /> {{ likes }} <span class="sr-only">个赞</span>
        </span>
        <div v-if="post.tags?.length" class="post-feed-card__tags">
          <button
            v-for="tag in post.tags" :key="tag" type="button" class="topic-pill card-control feed-topic"
            :aria-pressed="activeTag === tag" @click="$emit('topic', tag)"
          >#{{ tag }}</button>
        </div>
      </template>
      <template v-if="$slots.default" #default><slot /></template>
    </FeedEntry>
  </div>
</template>

<style scoped>
.post-feed-card__tags {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.feed-topic {
  min-height: 24px;
  padding: 2px 8px;
  font-size: var(--font-size-xs);
}

.post-feed-card__metric {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  font-variant-numeric: tabular-nums;
}

.post-feed-card__thumbnail {
  flex: 0 0 clamp(92px, 22%, 152px);
  aspect-ratio: 3 / 2;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}
</style>
