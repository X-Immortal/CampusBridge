<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Search } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Result, Schema } from '@/api/types'
import { contentSorts, contentTypes, postCategories } from '@/constants/community'
import { taskCategories } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import LoadState from '@/components/shared/LoadState.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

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
    <div class="feed-toolbar">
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
            placeholder="搜索任务或帖子，回车确认"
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
            class="sort-pill"
            :class="{ 'is-active': sortBy === value }"
            @click="selectSort(value as Query<'listContent'>['sortBy'])"
          >
            {{ label }}
          </button>
        </div>
      </div>
    </div>

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂时没有符合条件的动态" @retry="reload">
      <div class="feed-stream">
        <article
          v-for="item in data?.items"
          :key="`${item.itemType}-${item.sourceId}`"
          class="stream-card"
        >
          <div class="stream-card__head">
            <div class="stream-card__badges">
              <span class="stream-type" :class="item.itemType === 'TASK' ? 'stream-type--task' : 'stream-type--post'">
                {{ item.itemType ? contentTypes[item.itemType] : '' }}
              </span>
              <DisplayLabel :value="item.category" :labels="item.itemType === 'TASK' ? taskCategories : postCategories" />
              <span v-if="item.sourceId" class="mono muted">#{{ item.sourceId }}</span>
            </div>
            <span v-if="item.rewardType === 'POINTS'" class="reward-badge">{{ item.rewardAmount }} 积分</span>
            <span v-else-if="item.rewardType === 'OFFLINE'" class="reward-badge reward-badge--neutral">{{ item.rewardDescription || '线下报酬' }}</span>
          </div>

          <h2 class="stream-card__title">
            <router-link v-if="itemRoute(item)" class="link-title stretched-link" :to="itemRoute(item)!">
              {{ item.title }}
            </router-link>
            <span v-else>{{ item.title }}</span>
          </h2>

          <p v-if="item.summary" class="preserve-lines stream-card__summary">{{ item.summary }}</p>

          <div class="stream-card__foot muted">
            <div class="actions">
              <router-link
                v-if="item.authorId"
                class="stream-author stream-interactive"
                :to="{ name: 'user-profile', params: { userId: item.authorId } }"
              >
                {{ item.authorName || '同学' }}
              </router-link>
              <span v-if="item.createdAt" class="mono">{{ formatDateTime(item.createdAt) }}</span>
            </div>
            <div class="stream-interactive">
              <ChatStartButton v-if="item.itemType && item.sourceId" :peer-id="item.authorId" :context="{ type: item.itemType, id: item.sourceId }" />
            </div>
          </div>
        </article>
      </div>
    </LoadState>

    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.feed-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 14px;
  padding: 10px 12px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
}

.segment-group {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
}

.segment-btn {
  padding: 5px 12px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.segment-btn:hover {
  color: var(--color-text);
}

.segment-btn.is-active {
  background: var(--color-surface);
  color: var(--color-brand);
  border-color: var(--color-border-ink);
  box-shadow: 1px 1px 0 var(--color-border-ink);
}

.feed-toolbar__right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.feed-search {
  width: min(100%, 220px);
}

.sort-pills {
  display: inline-flex;
  gap: 4px;
}

.sort-pill {
  padding: 4px 9px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: all var(--transition-fast);
}

.sort-pill:hover {
  color: var(--color-text);
  background: var(--color-surface-hover);
}

.sort-pill.is-active {
  color: var(--color-brand);
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  font-weight: 600;
}

.feed-stream {
  display: grid;
  gap: 12px;
}

.stream-card {
  position: relative;
  display: grid;
  gap: 8px;
  padding: 15px 18px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), background-color var(--transition-fast);
}

.stream-card:hover {
  border-color: var(--color-brand);
  box-shadow: 3px 3px 0 var(--color-brand);
  background: var(--color-surface-elevated);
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
  gap: 8px;
}

.stream-type {
  padding: 1px 7px;
  font-size: var(--font-size-xs);
  font-weight: 700;
  border-radius: var(--radius-sm);
  border: 1px solid transparent;
}

.stream-type--task {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}

.stream-type--post {
  background: var(--color-info-bg);
  color: var(--color-info-text);
  border-color: var(--color-info-border);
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
  padding-top: 8px;
  border-top: 1px solid var(--color-border-soft);
}

.stream-interactive {
  position: relative;
  z-index: 2;
}

.stream-author {
  font-weight: 600;
  color: var(--color-text-secondary);
}

.stream-author:hover {
  color: var(--color-brand);
}
</style>
