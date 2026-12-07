<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight } from '@lucide/vue'
import { getRecommendations } from '@/api/discovery'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { taskCategories, rewardTypes } from '@/constants/task'
import { postCategories } from '@/constants/community'
import LoadState from '@/components/shared/LoadState.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

const router = useRouter()
const { data, loading, error, load } = useRequest<Result<'getRecommendations'>>()
const reload = () => load(getRecommendations)
void reload()
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="bulletin-grid">
      <el-card body-class="bulletin-body">
        <template #header>
          <div class="bulletin-header">
            <div class="bulletin-header__title">
              <span>最新招募任务</span>
              <span v-if="data?.latestTasks?.length" class="bulletin-count mono">{{ String(data.latestTasks.length).padStart(2, '0') }}</span>
            </div>
            <router-link v-if="router.hasRoute('tasks')" class="bulletin-more" :to="{ name: 'tasks' }">
              进入大厅
              <ArrowRight :size="14" aria-hidden="true" />
            </router-link>
          </div>
        </template>
        <el-empty v-if="!data?.latestTasks?.length" description="暂无招募中的任务" :image-size="64" />
        <ul v-else class="bulletin-list">
          <li v-for="item in data.latestTasks" :key="item.id" class="bulletin-row">
            <div class="bulletin-row__main">
              <div class="bulletin-row__top">
                <span v-if="item.id" class="bulletin-id mono">#{{ item.id }}</span>
                <router-link
                  v-if="item.id && router.hasRoute('task-detail')"
                  class="link-title"
                  :to="{ name: 'task-detail', params: { taskId: item.id } }"
                >
                  {{ item.title }}
                </router-link>
                <strong v-else>{{ item.title }}</strong>
                <DisplayLabel :value="item.category" :labels="taskCategories" />
              </div>
              <div class="bulletin-row__meta mono">
                <span v-if="item.campus">{{ item.campus }}</span>
                <span v-if="item.deadline">截止 {{ formatDateTime(item.deadline) }}</span>
              </div>
            </div>
            <div class="bulletin-row__aside">
              <span v-if="item.rewardType === 'POINTS'" class="reward-badge">{{ item.rewardAmount ?? 0 }} 积分</span>
              <span v-else-if="item.rewardType" class="reward-badge reward-badge--neutral">{{ rewardTypes[item.rewardType] }}</span>
            </div>
          </li>
        </ul>
      </el-card>

      <el-card body-class="bulletin-body">
        <template #header>
          <div class="bulletin-header">
            <div class="bulletin-header__title">
              <span>社区热议</span>
              <span v-if="data?.hotPosts?.length" class="bulletin-count mono">{{ String(data.hotPosts.length).padStart(2, '0') }}</span>
            </div>
            <router-link v-if="router.hasRoute('posts')" class="bulletin-more" :to="{ name: 'posts' }">
              逛社区
              <ArrowRight :size="14" aria-hidden="true" />
            </router-link>
          </div>
        </template>
        <el-empty v-if="!data?.hotPosts?.length" description="暂无热门帖子" :image-size="64" />
        <ul v-else class="bulletin-list">
          <li v-for="item in data.hotPosts" :key="item.id" class="bulletin-row bulletin-row--post">
            <div class="bulletin-row__top">
              <router-link
                v-if="item.id && router.hasRoute('post-detail')"
                class="link-title"
                :to="{ name: 'post-detail', params: { postId: item.id } }"
              >
                {{ item.title }}
              </router-link>
              <strong v-else>{{ item.title }}</strong>
              <DisplayLabel :value="item.category" :labels="postCategories" />
            </div>
            <div class="bulletin-row__post-meta mono">
              <span>{{ item.authorName || '同学' }}</span>
              <span>{{ item.replyCount ?? 0 }} 回复 · {{ item.likeCount ?? 0 }} 赞</span>
            </div>
          </li>
        </ul>
      </el-card>
    </div>
  </LoadState>
</template>

<style scoped>
.bulletin-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.32fr) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}

.bulletin-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.bulletin-header__title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.bulletin-count {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  padding: 1px 6px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.bulletin-more {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}

.bulletin-more:hover {
  color: var(--color-brand-hover);
}

:deep(.bulletin-body) {
  padding: 0;
}

.bulletin-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.bulletin-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  padding: 13px 18px;
  transition: background-color var(--transition-fast);
}

.bulletin-row + .bulletin-row {
  border-top: 1px solid var(--color-border-soft);
}

.bulletin-row:hover {
  background: var(--color-surface-hover);
}

.bulletin-row--post {
  display: grid;
  gap: 6px;
}

.bulletin-row__main {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.bulletin-row__top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.bulletin-id {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.bulletin-row__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.bulletin-row__post-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.bulletin-row__aside {
  flex-shrink: 0;
}

@media (max-width: 860px) {
  .bulletin-grid {
    grid-template-columns: 1fr;
  }
}
</style>
