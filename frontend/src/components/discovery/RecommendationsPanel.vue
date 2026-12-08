<script setup lang="ts">
import { getRecommendations } from '@/api/discovery'
import { listTasks } from '@/api/task'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import TaskReward from '@/components/task/TaskReward.vue'

const props = defineProps<{ postsOnly?: boolean }>()
const posts = useRequest<Result<'getRecommendations'>>()
void posts.load(getRecommendations)
const tasks = useRequest<Result<'listTasks'>>()
if (!props.postsOnly) void tasks.load(() => listTasks({ size: 4, sortBy: 'CREATED_AT_DESC' }))
</script>

<template>
  <section v-if="!postsOnly" class="paper-surface ranking" aria-label="最新招募">
    <div class="ranking__heading"><h2>最新招募</h2><router-link :to="{ name: 'tasks' }">任务大厅</router-link></div>
    <ul v-if="tasks.data.value?.items?.length">
      <li v-for="item in tasks.data.value.items" :key="item.id">
        <router-link v-if="item.id" :to="{ name: 'task-detail', params: { taskId: item.id } }">
          <span>{{ item.title }}</span>
          <TaskReward :type="item.rewardType" :amount="item.rewardAmount" />
        </router-link>
      </li>
    </ul>
    <p v-else class="muted">{{ tasks.loading.value ? '正在读取' : '暂无招募' }}</p>
  </section>
  <section class="paper-surface ranking" aria-label="社区热议">
    <div class="ranking__heading"><h2>社区热议</h2><router-link :to="{ name: 'posts' }">看帖子</router-link></div>
    <ul v-if="posts.data.value?.hotPosts?.length">
      <li v-for="item in posts.data.value.hotPosts.slice(0, 4)" :key="item.id">
        <router-link v-if="item.id" :to="{ name: 'post-detail', params: { postId: item.id } }">
          <span>{{ item.title }}</span>
          <small class="tabular">{{ item.replyCount ?? 0 }} 回复</small>
        </router-link>
      </li>
    </ul>
    <p v-else class="muted">{{ posts.loading.value ? '正在读取' : '暂无讨论' }}</p>
  </section>
</template>

<style scoped>
.ranking { padding: 14px 15px 7px; }
.ranking__heading { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; }
.ranking__heading h2 { margin: 0; font-size: var(--font-size-base); }
.ranking__heading a { white-space: nowrap; color: var(--color-brand); font-size: var(--font-size-xs); }
.ranking ul { list-style: none; margin: 8px 0 0; padding: 0; }
.ranking li + li { border-top: 1px solid var(--color-border-soft); }
.ranking li a { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: baseline; gap: 8px; padding-block: 8px; font-size: var(--font-size-sm); }
.ranking li a:hover > span:first-child { color: var(--color-brand); }
.ranking li a > span:first-child { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ranking small { color: var(--color-text-muted); white-space: nowrap; }
.ranking p { margin: 10px 0 7px; font-size: var(--font-size-sm); }
</style>
