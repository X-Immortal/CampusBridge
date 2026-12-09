<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Schema } from '@/api/types'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PostCard from '@/components/community/PostCard.vue'
import TaskCard, { type TaskCardItem } from '@/components/task/TaskCard.vue'

const props = withDefaults(defineProps<{
  sortBy?: Query<'listContent'>['sortBy']
}>(), { sortBy: 'CREATED_AT' })

const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)

const feed = useInfiniteFeed<Schema<'ContentItemView'>>({
  cacheKey: () => JSON.stringify(['discovery', keyword.value, tag.value, props.sortBy]),
  pageSize: 12,
  getKey: item => `${item.itemType}-${item.sourceId}`,
  fetchPage: (page, size) => listContent({ keyword: keyword.value, tag: tag.value, sortBy: props.sortBy, page, size })
})

watch([keyword, tag, () => props.sortBy], () => { void feed.restore() }, { immediate: true })

function postSummary(item: Schema<'ContentItemView'>) {
  return {
    id: item.sourceId,
    authorId: item.authorId,
    title: item.title,
    content: item.summary,
    authorName: item.authorName,
    createdAt: item.createdAt,
    tags: item.tags
  }
}

function taskSummary(item: Schema<'ContentItemView'>): TaskCardItem {
  return {
    id: item.sourceId,
    requesterId: item.authorId,
    title: item.title,
    description: item.summary,
    category: item.category,
    rewardType: item.rewardType,
    rewardAmount: item.rewardAmount,
    rewardDescription: item.rewardDescription,
    requesterName: item.authorName,
    createdAt: item.createdAt
  }
}
</script>

<template>
  <div v-if="keyword || tag" class="active-filter-strip" aria-label="当前筛选">
    <router-link
      v-if="keyword"
      class="filter-token"
      :aria-label="'清除搜索 ' + keyword"
      :to="{ name: 'home', query: { ...route.query, q: undefined } }"
    >
      搜索：{{ keyword }} <X :size="13" aria-hidden="true" />
    </router-link>
    <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="emit('topic', tag)">
      #{{ tag }} <X :size="13" aria-hidden="true" />
    </button>
    <span v-if="feed.total.value !== undefined" class="muted tabular feed-strip-count">共 {{ feed.total.value }} 条</span>
  </div>

  <LoadState
    :loading="feed.loading.value"
    :error="feed.error.value"
    :empty="feed.empty.value"
    empty-text="没有找到相关动态"
    @retry="feed.reload"
  >
    <div class="feed-stream">
      <template v-for="item in feed.items.value" :key="`${item.itemType}-${item.sourceId}`">
        <PostCard
          v-if="item.itemType === 'POST'"
          :post="postSummary(item)"
          :active-tag="tag"
          :show-status="false"
          @topic="emit('topic', $event)"
        />
        <TaskCard v-else-if="item.itemType === 'TASK'" :task="taskSummary(item)" />
      </template>
    </div>

    <InfiniteFeedFooter
      :count="feed.items.value.length"
      :total="feed.total.value"
      :has-more="feed.hasMore.value"
      :loading="feed.loading.value"
      :loading-more="feed.loadingMore.value"
      :error="feed.loadMoreError.value"
      item-label="条动态"
      @load-more="feed.loadMore"
    />
  </LoadState>
</template>

<style scoped>
.feed-strip-count {
  margin-left: auto;
}
</style>
