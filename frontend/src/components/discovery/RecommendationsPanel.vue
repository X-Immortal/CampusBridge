<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight } from '@lucide/vue'
import { getRecommendations } from '@/api/discovery'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { rewardTypes } from '@/constants/task'

const router = useRouter()
const { data, load } = useRequest<Result<'getRecommendations'>>()
void load(getRecommendations)
</script>

<template>
  <section
    v-if="data?.latestTasks?.length || data?.hotPosts?.length"
    class="digest-strip"
    aria-label="精选速览"
  >
    <div class="digest-col">
      <div class="digest-col__head">
        <span class="digest-col__title">最新招募</span>
        <router-link v-if="router.hasRoute('tasks')" class="digest-col__more" :to="{ name: 'tasks' }">
          任务大厅
          <ArrowRight :size="12" aria-hidden="true" />
        </router-link>
      </div>
      <ul class="digest-list">
        <li v-for="item in (data?.latestTasks ?? []).slice(0, 3)" :key="item.id">
          <router-link
            v-if="item.id && router.hasRoute('task-detail')"
            class="digest-row"
            :to="{ name: 'task-detail', params: { taskId: item.id } }"
          >
            <span class="digest-row__title">{{ item.title }}</span>
            <span class="digest-row__meta tabular">
              <template v-if="item.rewardType === 'POINTS'">托管 {{ item.rewardAmount ?? 0 }} 积分</template>
              <template v-else-if="item.rewardType">{{ rewardTypes[item.rewardType] }}</template>
            </span>
          </router-link>
        </li>
      </ul>
    </div>

    <div class="digest-col">
      <div class="digest-col__head">
        <span class="digest-col__title">社区热议</span>
        <router-link v-if="router.hasRoute('posts')" class="digest-col__more" :to="{ name: 'posts' }">
          全部帖子
          <ArrowRight :size="12" aria-hidden="true" />
        </router-link>
      </div>
      <ul class="digest-list">
        <li v-for="item in (data?.hotPosts ?? []).slice(0, 3)" :key="item.id">
          <router-link
            v-if="item.id && router.hasRoute('post-detail')"
            class="digest-row"
            :to="{ name: 'post-detail', params: { postId: item.id } }"
          >
            <span class="digest-row__title">{{ item.title }}</span>
            <span class="digest-row__meta tabular">{{ item.replyCount ?? 0 }} 回复 · {{ item.likeCount ?? 0 }} 赞</span>
          </router-link>
        </li>
      </ul>
    </div>
  </section>
</template>

<style scoped>
.digest-strip {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.digest-col {
  min-width: 0;
  padding: 12px 18px;
}

.digest-col + .digest-col {
  border-left: 1px solid var(--color-border);
}

.digest-col__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.digest-col__title {
  font-size: var(--font-size-xs);
  font-weight: 700;
  color: var(--color-text-muted);
  letter-spacing: 0.04em;
}

.digest-col__more {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}

.digest-col__more:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.digest-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 2px;
}

.digest-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 4px 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  transition: color var(--transition-fast);
}

.digest-row:hover {
  color: var(--color-brand);
}

.digest-row__title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 500;
}

.digest-row__meta {
  flex-shrink: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

@media (max-width: 720px) {
  .digest-strip {
    grid-template-columns: 1fr;
  }

  .digest-col + .digest-col {
    border-left: none;
    border-top: 1px solid var(--color-border);
  }
}
</style>
