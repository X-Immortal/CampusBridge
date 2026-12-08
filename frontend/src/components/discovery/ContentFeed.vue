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

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
  page.value = 1
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
  page.value = 1
}

function categoryLabel(item: Schema<'ContentItemView'>) {
  if (!item.category) return ''
  return item.itemType === 'TASK'
    ? (taskCategories[item.category as keyof typeof taskCategories] ?? item.category)
    : (postCategories[item.category as keyof typeof postCategories] ?? item.category)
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
    <section class="paper-list">
      <div class="paper-list__head">
        <div class="tab-strip" role="tablist" aria-label="内容类型">
          <button
            type="button"
            role="tab"
            class="tab-strip__btn"
            :class="{ 'is-active': scope === 'ALL' }"
            :aria-selected="scope === 'ALL'"
            @click="selectScope('ALL')"
          >
            全部
          </button>
          <button
            type="button"
            role="tab"
            class="tab-strip__btn"
            :class="{ 'is-active': scope === 'TASK' }"
            :aria-selected="scope === 'TASK'"
            @click="selectScope('TASK')"
          >
            互助任务
          </button>
          <button
            type="button"
            role="tab"
            class="tab-strip__btn"
            :class="{ 'is-active': scope === 'POST' }"
            :aria-selected="scope === 'POST'"
            @click="selectScope('POST')"
          >
            社区帖子
          </button>
        </div>

        <div class="feed-controls">
          <form class="feed-search" @submit.prevent="submitSearch">
            <el-input
              v-model="keyword"
              size="small"
              clearable
              placeholder="搜索动态…"
              @clear="clearSearch"
            >
              <template #prefix>
                <Search :size="14" aria-hidden="true" />
              </template>
            </el-input>
          </form>

          <el-select v-model="sortBy" size="small" style="width: 108px" aria-label="排序方式" @change="page = 1">
            <el-option v-for="(label, value) in contentSorts" :key="value" :label="label" :value="value" />
          </el-select>

          <slot name="actions" />
        </div>
      </div>

      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前筛选下暂无内容" @retry="reload">
        <div class="feed-rows">
          <article v-for="item in data?.items ?? []" :key="`${item.itemType}-${item.sourceId}`" class="paper-list__row feed-row">
            <div class="feed-row__main">
              <div class="feed-row__headline">
                <span class="feed-row__kind">{{ item.itemType ? contentTypes[item.itemType] : '' }}</span>
                <router-link v-if="itemRoute(item)" class="feed-row__title" :to="itemRoute(item)!">
                  {{ item.title }}
                </router-link>
                <strong v-else class="feed-row__title">{{ item.title }}</strong>
              </div>

              <p v-if="item.summary" class="feed-row__summary">{{ item.summary }}</p>

              <div class="feed-row__meta tabular">
                <span class="feed-row__author">
                  <UserAvatar :name="item.authorName" size="xs" />
                  <span>{{ item.authorName || '同学' }}</span>
                </span>
                <span v-if="categoryLabel(item)" class="meta-sep">·</span>
                <span v-if="categoryLabel(item)">{{ categoryLabel(item) }}</span>
                <span v-if="item.sortTime" class="meta-sep">·</span>
                <time v-if="item.sortTime" :datetime="item.sortTime" :title="formatDateTime(item.sortTime)">
                  {{ formatRelativeTime(item.sortTime) }}
                </time>
              </div>
            </div>

            <div class="feed-row__side">
              <TaskReward
                v-if="item.itemType === 'TASK'"
                :type="item.rewardType"
                :amount="item.rewardAmount"
                :description="item.rewardDescription"
              />
              <span v-else class="feed-row__post-hint">社区讨论</span>
              <ChatStartButton
                v-if="item.authorId && item.itemType && item.sourceId"
                :peer-id="item.authorId"
                :context="{ type: item.itemType, id: item.sourceId }"
                size="small"
                link
              />
            </div>
          </article>
        </div>
      </LoadState>
    </section>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </div>
</template>

<style scoped>
.feed-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.feed-search {
  width: 196px;
  max-width: 100%;
}

.feed-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px 24px;
}

.feed-row__main {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.feed-row__headline {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
}

.feed-row__kind {
  flex-shrink: 0;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
  padding: 0 6px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xs);
  background: var(--color-surface-subtle);
  line-height: 1.5;
}

.feed-row__title {
  font-size: 0.98rem;
  font-weight: 600;
  color: var(--color-text);
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--transition-fast);
}

.feed-row:hover .feed-row__title {
  color: var(--color-brand);
}

.feed-row__summary {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.feed-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.feed-row__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-secondary);
}

.meta-sep {
  opacity: 0.55;
}

.feed-row__side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex-shrink: 0;
}

.feed-row__post-hint {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

@media (max-width: 680px) {
  .feed-search {
    width: 100%;
    flex: 1 1 180px;
  }

  .feed-row {
    grid-template-columns: 1fr;
    gap: 10px;
  }

  .feed-row__side {
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
  }
}
</style>
