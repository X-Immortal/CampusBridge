<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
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

const router = useRouter()
const page = ref(1)
const filters = reactive<Query<'listContent'>>({ keyword: '', itemTypes: [], sortBy: 'CREATED_AT' })
const applied = ref<Query<'listContent'>>({ sortBy: 'CREATED_AT' })
const { data, loading, error, load } = useRequest<Result<'listContent'>>()
const reload = () => load(() => listContent({ ...applied.value, page: page.value, size: 12 }))
watch([page, applied], reload, { immediate: true })

function search() {
  applied.value = {
    keyword: filters.keyword || undefined,
    itemTypes: filters.itemTypes?.length ? [...filters.itemTypes] : undefined,
    sortBy: filters.sortBy
  }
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
  <el-card>
    <template #header>
      <div class="feed-head">
        <span>综合内容流</span>
        <span class="muted">按时间或热度检索全站任务与帖子</span>
      </div>
    </template>

    <div class="stack">
      <el-form class="feed-filters" inline :model="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model.trim="filters.keyword" clearable placeholder="搜索任务或帖子" style="width: 210px" />
        </el-form-item>
        <el-form-item label="内容类型">
          <el-select v-model="filters.itemTypes" multiple clearable placeholder="全部" style="width: 12rem">
            <el-option v-for="(label, value) in contentTypes" :key="value" :value="value" :label="label" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-select v-model="filters.sortBy" style="width: 9rem">
            <el-option v-for="(label, value) in contentSorts" :key="value" :value="value" :label="label" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit">搜索</el-button>
        </el-form-item>
      </el-form>

      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有符合条件的内容" @retry="reload">
        <div class="feed-list">
          <article v-for="item in data?.items" :key="`${item.itemType}-${item.sourceId}`" class="feed-item">
            <div class="feed-item__top">
              <div class="actions">
                <router-link v-if="itemRoute(item)" class="link-title" :to="itemRoute(item)!">{{ item.title }}</router-link>
                <strong v-else>{{ item.title }}</strong>
                <DisplayLabel :value="item.itemType" :labels="contentTypes" />
                <DisplayLabel :value="item.category" :labels="item.itemType === 'TASK' ? taskCategories : postCategories" />
              </div>
              <span v-if="item.rewardType === 'POINTS'" class="reward-badge">{{ item.rewardAmount }} 积分</span>
              <span v-else-if="item.rewardType === 'OFFLINE'" class="reward-badge reward-badge--neutral">{{ item.rewardDescription || '线下报酬' }}</span>
            </div>
            <p v-if="item.summary" class="preserve-lines feed-item__summary">{{ item.summary }}</p>
            <div class="feed-item__footer muted">
              <div class="actions">
                <router-link v-if="item.authorId" class="feed-author" :to="{ name: 'user-profile', params: { userId: item.authorId } }">{{ item.authorName }}</router-link>
                <span v-if="item.createdAt" class="mono">{{ formatDateTime(item.createdAt) }}</span>
              </div>
              <ChatStartButton v-if="item.itemType && item.sourceId" :peer-id="item.authorId" :context="{ type: item.itemType, id: item.sourceId }" />
            </div>
          </article>
        </div>
      </LoadState>
      <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
    </div>
  </el-card>
</template>

<style scoped>
.feed-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.feed-filters {
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--color-border);
}

.feed-filters :deep(.el-form-item) {
  margin-bottom: 8px;
}

.feed-list {
  display: grid;
  gap: 12px;
}

.feed-item {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
  background: var(--color-surface-elevated);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.feed-item:hover {
  border-color: var(--color-border-ink);
  box-shadow: var(--shadow-sm);
}

.feed-item__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.feed-item__summary {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.feed-item__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 8px;
  border-top: 1px solid var(--color-border-soft);
}

.feed-author {
  font-weight: 500;
  color: var(--color-text-secondary);
}

.feed-author:hover {
  color: var(--color-brand);
}
</style>
