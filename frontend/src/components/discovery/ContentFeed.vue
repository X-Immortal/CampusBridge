<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Result, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import PostCard from '@/components/community/PostCard.vue'
import TaskCard, { type TaskCardItem } from '@/components/task/TaskCard.vue'

const props = withDefaults(defineProps<{
  sortBy?: Query<'listContent'>['sortBy']
}>(), { sortBy: 'CREATED_AT' })

const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const page = ref(1)
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const { data, loading, error, load } = useRequest<Result<'listContent'>>()
const reload = () => load(() => listContent({ keyword: keyword.value, tag: tag.value, sortBy: props.sortBy, page: page.value, size: 12 }))

watch([keyword, tag, () => props.sortBy], () => { page.value = 1 }, { flush: 'sync' })
watch([page, keyword, tag, () => props.sortBy], reload, { immediate: true })

function postSummary(item: Schema<'ContentItemView'>) {
  return {
    id: item.sourceId,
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
    <span v-if="data?.total !== undefined" class="muted tabular feed-strip-count">共 {{ data.total }} 条</span>
  </div>

  <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有找到相关动态" @retry="reload">
    <div class="feed-stream">
      <template v-for="item in data?.items ?? []" :key="`${item.itemType}-${item.sourceId}`">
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
  </LoadState>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
.feed-strip-count {
  margin-left: auto;
}
</style>
