<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Result, Schema } from '@/api/types'
import { contentSorts } from '@/constants/community'
import { taskCategories } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import PostCard from '@/components/community/PostCard.vue'
import FeedEntry from './FeedEntry.vue'

const route = useRoute()
const router = useRouter()
const page = ref(1)
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const sortBy = ref<Query<'listContent'>['sortBy']>('CREATED_AT')
const { data, loading, error, load } = useRequest<Result<'listContent'>>()
const reload = () => load(() => listContent({ keyword: keyword.value, tag: tag.value, sortBy: sortBy.value, page: page.value, size: 12 }))

watch([keyword, tag, sortBy], () => { page.value = 1 }, { flush: 'sync' })
watch([page, keyword, tag, sortBy], reload, { immediate: true })

function topic(next: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

function taskCategory(value?: string) {
  return value && Object.hasOwn(taskCategories, value) ? taskCategories[value as keyof typeof taskCategories] : undefined
}

function postSummary(item: Schema<'ContentItemView'>) {
  return {
    id: item.sourceId, title: item.title, content: item.summary, authorName: item.authorName,
    createdAt: item.createdAt, tags: item.tags
  }
}
</script>

<template>
  <section class="paper-surface">
    <div class="browse-toolbar">
      <div class="browse-toolbar__filters">
        <h2 v-if="!keyword && !tag" class="feed-heading">校园动态</h2>
        <router-link v-if="keyword" class="filter-token" :aria-label="'清除搜索 ' + keyword" :to="{ name: 'home', query: { ...route.query, q: undefined } }">
          {{ keyword }} <X :size="13" aria-hidden="true" />
        </router-link>
        <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="topic(tag)">
          #{{ tag }} <X :size="13" aria-hidden="true" />
        </button>
      </div>
      <el-select v-model="sortBy" size="small" class="feed-sort" aria-label="动态排序">
        <el-option v-for="(label, value) in contentSorts" :key="value" :label="label" :value="value" />
      </el-select>
    </div>
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有找到相关动态" @retry="reload">
      <div class="mixed-feed">
        <template v-for="item in data?.items ?? []" :key="`${item.itemType}-${item.sourceId}`">
          <PostCard v-if="item.itemType === 'POST'" :post="postSummary(item)" :active-tag="tag" :show-status="false" @topic="topic" />
          <FeedEntry
            v-else-if="item.itemType === 'TASK'"
            :title="item.title" :summary="item.summary" :author="item.authorName" :created-at="item.createdAt"
            :destination="item.sourceId ? { name: 'task-detail', params: { taskId: item.sourceId } } : undefined"
          >
            <template #footer>
              <TaskReward :type="item.rewardType" :amount="item.rewardAmount" />
              <span v-if="taskCategory(item.category)">{{ taskCategory(item.category) }}</span>
            </template>
          </FeedEntry>
        </template>
      </div>
    </LoadState>
  </section>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
.feed-heading { margin: 0; font-size: var(--font-size-base); }
.feed-sort { width: 112px; }
.mixed-feed > * + * { border-top: 1px solid var(--color-border-soft); }
</style>
