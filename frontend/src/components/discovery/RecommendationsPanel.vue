<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight, Flame, MapPin, MessageSquare, ThumbsUp } from '@lucide/vue'
import { getRecommendations } from '@/api/discovery'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { rewardTypes } from '@/constants/task'
import LoadState from '@/components/shared/LoadState.vue'

const router = useRouter()
const { data, loading, error, load } = useRequest<Result<'getRecommendations'>>()
const reload = () => load(getRecommendations)
void reload()
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="rail-stack">
      <el-card body-class="digest-body">
        <template #header>
          <div class="digest-head">
            <span>最新招募</span>
            <router-link v-if="router.hasRoute('tasks')" class="digest-more" :to="{ name: 'tasks' }">
              全部
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </template>
        <el-empty v-if="!data?.latestTasks?.length" description="暂无招募任务" :image-size="48" />
        <ul v-else class="digest-list">
          <li v-for="item in data.latestTasks.slice(0, 5)" :key="item.id" class="digest-row">
            <router-link
              v-if="item.id && router.hasRoute('task-detail')"
              class="digest-link"
              :to="{ name: 'task-detail', params: { taskId: item.id } }"
            >
              <span class="digest-title">{{ item.title }}</span>
              <span class="digest-sub tabular">
                <span class="digest-meta">
                  <MapPin :size="12" aria-hidden="true" />
                  {{ item.campus || '校园' }}
                </span>
                <span v-if="item.rewardType === 'POINTS'" class="digest-points">{{ item.rewardAmount ?? 0 }} 积分</span>
                <span v-else-if="item.rewardType" class="digest-reward-text">{{ rewardTypes[item.rewardType] }}</span>
              </span>
            </router-link>
          </li>
        </ul>
      </el-card>

      <el-card body-class="digest-body">
        <template #header>
          <div class="digest-head">
            <span class="digest-head__title">
              <Flame :size="15" class="digest-head__icon" aria-hidden="true" />
              社区热议
            </span>
            <router-link v-if="router.hasRoute('posts')" class="digest-more" :to="{ name: 'posts' }">
              全部
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </template>
        <el-empty v-if="!data?.hotPosts?.length" description="暂无热门帖子" :image-size="48" />
        <ul v-else class="digest-list">
          <li v-for="item in data.hotPosts.slice(0, 5)" :key="item.id" class="digest-row">
            <router-link
              v-if="item.id && router.hasRoute('post-detail')"
              class="digest-link"
              :to="{ name: 'post-detail', params: { postId: item.id } }"
            >
              <span class="digest-title">{{ item.title }}</span>
              <span class="digest-sub tabular">
                <span>{{ item.authorName || '同学' }}</span>
                <span class="digest-stats">
                  <span class="digest-meta"><MessageSquare :size="11" aria-hidden="true" />{{ item.replyCount ?? 0 }}</span>
                  <span class="digest-meta"><ThumbsUp :size="11" aria-hidden="true" />{{ item.likeCount ?? 0 }}</span>
                </span>
              </span>
            </router-link>
          </li>
        </ul>
      </el-card>
    </div>
  </LoadState>
</template>

<style scoped>
.rail-stack {
  display: grid;
  gap: 16px;
}

.digest-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.digest-head__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.digest-head__icon {
  color: var(--color-warning);
}

.digest-more {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}

:deep(.digest-body) {
  padding: 4px 0;
}

.digest-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.digest-row + .digest-row {
  border-top: 1px solid var(--color-border-soft);
}

.digest-link {
  display: grid;
  gap: 5px;
  padding: 11px 18px;
  transition: background-color var(--transition-fast);
}

.digest-link:hover {
  background: var(--color-surface-hover);
}

.digest-link:hover .digest-title {
  color: var(--color-brand);
}

.digest-title {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--transition-fast);
}

.digest-sub {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.digest-meta {
  display: inline-flex;
  align-items: center;
  gap: 3px;
}

.digest-stats {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.digest-points {
  font-weight: 700;
  color: var(--color-gold);
}

.digest-reward-text {
  color: var(--color-text-secondary);
}
</style>
