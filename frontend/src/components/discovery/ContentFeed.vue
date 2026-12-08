<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Search } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Result, Schema } from '@/api/types'
import { contentSorts, contentTypes, postCategories } from '@/constants/community'
import { taskCategories } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import LoadState from '@/components/shared/LoadState.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import TaskReward from '@/components/task/TaskReward.vue'

type FeedScope = 'ALL' | 'TASK' | 'POST'

const router = useRouter()
const page = ref(1)
const scope = ref<FeedScope>('ALL')
const keyword = ref('')
const submittedKeyword = ref('')
const sortBy = ref<Query<'listContent'>['sortBy']>('CREATED_AT')

const { data, loading, error, load } = useRequest<Result<'listContent'>>()

const reload = () => load(() => listContent({
  keyword: submittedKeyword.value || undefined,
  itemTypes: scope.value === 'ALL' ? undefined : [scope.value],
  sortBy: sortBy.value,
  page: page.value,
  size: 12
}))

watch([page, scope, sortBy, submittedKeyword], reload, { immediate: true })

function selectScope(next: FeedScope) {
  if (scope.value === next) return
  scope.value = next
  page.value = 1
}

function selectSort(next: Query<'listContent'>['sortBy']) {
  if (sortBy.value === next) return
  sortBy.value = next
  page.value = 1
}

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
  page.value = 1
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
  page.value = 1
}

function itemRoute(item: Schema<'ContentItemView'>) {
  if (item.itemType === 'TASK' && item.sourceId && router.hasRoute('task-detail')) {
    return { name: 'task-detail', params: { taskId: item.sourceId } }
  }
  if (item.itemType === 'POST' && item.sourceId && router.hasRoute('post-detail')) {
    return { name: 'post-detail', params: { postId: item.sourceId } }
  }
}
</script>

<template>
  <div class="stack">
    <div class="surface-bar">
      <div class="segment-group" role="tablist" aria-label="内容类型筛选">
        <button
          type="button"
          role="tab"
          class="segment-btn"
          :class="{ 'is-active': scope === 'ALL' }"
          :aria-selected="scope === 'ALL'"
          @click="selectScope('ALL')"
        >
          全部动态
        </button>
        <button
          type="button"
          role="tab"
          class="segment-btn"
          :class="{ 'is-active': scope === 'TASK' }"
          :aria-selected="scope === 'TASK'"
          @click="selectScope('TASK')"
        >
          互助任务
        </button>
        <button
          type="button"
          role="tab"
          class="segment-btn"
          :class="{ 'is-active': scope === 'POST' }"
          :aria-selected="scope === 'POST'"
          @click="selectScope('POST')"
        >
          社区帖子
        </button>
      </div>

      <div class="feed-toolbar__right">
        <form class="feed-search" @submit.prevent="submitSearch">
          <el-input
            v-model="keyword"
            size="small"
            clearable
            placeholder="搜索关键词，回车查询"
            @clear="clearSearch"
          >
            <template #prefix>
              <Search :size="14" aria-hidden="true" />
            </template>
          </el-input>
        </form>

        <div class="sort-pills" aria-label="排序方式">
          <button
            v-for="(label, value) in contentSorts"
            :key="value"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': sortBy === value }"
            @click="selectSort(value as Query<'listContent'>['sortBy'])"
          >
            {{ label }}
          </button>
        </div>
      </div>
    </div>

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前筛选条件下暂无动态" @retry="reload">
      <div class="feed-stream">
        <article
          v-for="item in data?.items"
          :key="`${item.itemType}-${item.sourceId}`"
          class="stream-card"
        >
          <div class="stream-card__head">
            <div class="stream-card__badges">
              <DisplayLabel :value="item.itemType" :labels="contentTypes" :dot="false" />
              <DisplayLabel
                :value="item.category"
                :labels="item.itemType === 'TASK' ? taskCategories : postCategories"
                tone="neutral"
                :dot="false"
              />
            </div>
            <TaskReward
              v-if="item.itemType === 'TASK' && item.rewardType"
              :type="item.rewardType"
              :amount="item.rewardAmount"
              :description="item.rewardDescription"
            />
          </div>

          <h2 class="stream-card__title">
            <router-link v-if="itemRoute(item)" class="link-title stretched-link" :to="itemRoute(item)!">
              {{ item.title }}
            </router-link>
            <span v-else>{{ item.title }}</span>
          </h2>

          <p v-if="item.summary" class="preserve-lines stream-card__summary">{{ item.summary }}</p>

          <div class="stream-card__foot">
            <div class="stream-card__author">
              <UserAvatar :name="item.authorName" size="xs" />
              <router-link
                v-if="item.authorId"
                class="stream-author stream-interactive"
                :to="{ name: 'user-profile', params: { userId: item.authorId } }"
              >
                {{ item.authorName || '同学' }}
              </router-link>
              <span v-else class="stream-author">{{ item.authorName || '同学' }}</span>
              <time
                v-if="item.createdAt"
                :datetime="item.createdAt"
                :title="formatDateTime(item.createdAt)"
                class="stream-time tabular"
              >
                {{ formatRelativeTime(item.createdAt) }}
              </time>
            </div>
            <div class="stream-interactive">
              <ChatStartButton
                v-if="item.itemType && item.sourceId"
                size="small"
                :peer-id="item.authorId"
                :context="{ type: item.itemType, id: item.sourceId }"
              />
            </div>
          </div>
        </article>
      </div>
    </LoadState>

    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.feed-toolbar__right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.feed-search {
  width: 210px;
  max-width: 100%;
}

.sort-pills {
  display: inline-flex;
  gap: 6px;
}

.feed-stream {
  display: grid;
  gap: 12px;
}

.stream-card {
  position: relative;
  display: grid;
  gap: 10px;
  padding: 18px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}

.stream-card:hover {
  border-color: var(--color-brand);
  box-shadow: var(--shadow-card-hover);
}

.stream-card__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.stream-card__badges {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.deadline-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  padding: 2px 6px;
}

.deadline-pill--urgent {
  color: var(--color-warning-text);
  background: var(--color-warning-bg);
  border-radius: var(--radius-sm);
  font-weight: 600;
}

.stream-card__title {
  margin: 0;
  font-size: var(--font-size-lg);
  line-height: 1.4;
}

.stretched-link::after {
  content: "";
  position: absolute;
  inset: 0;
  z-index: 1;
}

.stream-card__summary {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.65;
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.stream-card__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.stream-card__author {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.stream-interactive {
  position: relative;
  z-index: 2;
}

.stream-author {
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
}

.stream-author:hover {
  color: var(--color-brand);
}

.stream-time {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}
</style>
