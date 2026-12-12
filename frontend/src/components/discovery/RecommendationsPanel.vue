<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowUpRight } from '@lucide/vue'
import { getRecommendations } from '@/api/discovery'
import { listTasks } from '@/api/task'
import type { Result } from '@/api/types'
import { formatDeadlineStatus } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import TaskReward from '@/components/task/TaskReward.vue'

const props = defineProps<{ postsOnly?: boolean; excludePostId?: number }>()
const activeTab = ref<'tasks' | 'posts'>(props.postsOnly ? 'posts' : 'tasks')

const posts = useRequest<Result<'getRecommendations'>>()
void posts.load(getRecommendations)
const suggestedPosts = computed(() => posts.data.value?.hotPosts?.filter(item => item.id !== props.excludePostId).slice(0, 6))
const tasks = useRequest<Result<'listTasks'>>()
if (!props.postsOnly) void tasks.load(() => listTasks({ size: 6, sortBy: 'CREATED_AT_DESC' }))
</script>

<template>
  <section class="paper-surface ranking" :aria-label="postsOnly ? '推荐帖子' : '推荐任务与推荐帖子'">
    <div class="ranking__heading">
      <div v-if="!postsOnly" class="ranking__tabs" role="tablist" aria-label="右侧榜单切换">
        <button
          type="button"
          role="tab"
          class="ranking__tab"
          :aria-selected="activeTab === 'tasks'"
          @click="activeTab = 'tasks'"
        >
          推荐任务
        </button>
        <button
          type="button"
          role="tab"
          class="ranking__tab"
          :aria-selected="activeTab === 'posts'"
          @click="activeTab = 'posts'"
        >
          推荐帖子
        </button>
      </div>
      <h2 v-else>推荐帖子</h2>

      <router-link v-if="!postsOnly && activeTab === 'tasks'" :to="{ name: 'home', query: { view: 'tasks' } }">
        全部 <ArrowUpRight :size="13" aria-hidden="true" />
      </router-link>
      <router-link v-else-if="!postsOnly" :to="{ name: 'home', query: { view: 'posts' } }">
        全部 <ArrowUpRight :size="13" aria-hidden="true" />
      </router-link>
    </div>

    <template v-if="!postsOnly && activeTab === 'tasks'">
      <ul v-if="tasks.data.value?.items?.length">
        <li v-for="item in tasks.data.value.items" :key="item.id">
          <router-link v-if="item.id" class="ranking__task" :to="{ name: 'task-detail', params: { taskId: item.id } }">
            <div class="ranking__task-main">
              <span class="ranking__title">{{ item.title }}</span>
              <small class="ranking__sub">{{ item.campus || '校内' }} · {{ formatDeadlineStatus(item.deadline).text }}</small>
            </div>
            <TaskReward :type="item.rewardType" :amount="item.rewardAmount" />
          </router-link>
        </li>
      </ul>
      <p v-else class="muted">{{ tasks.loading.value ? '正在读取' : '暂无招募' }}</p>
    </template>

    <template v-else>
      <ul v-if="suggestedPosts?.length">
        <li v-for="(item, index) in suggestedPosts" :key="item.id">
          <router-link v-if="item.id" class="ranking__post" :to="{ name: 'post-detail', params: { postId: item.id } }">
            <span class="ranking__index tabular" :class="{ 'is-top': index < 3 }">{{ index + 1 }}</span>
            <span class="ranking__title">{{ item.title }}</span>
            <small class="tabular">{{ item.replyCount ?? 0 }} 回复</small>
          </router-link>
        </li>
      </ul>
      <p v-else class="muted">{{ posts.loading.value ? '正在读取' : '暂无讨论' }}</p>
    </template>
  </section>
</template>

<style scoped>
.ranking {
  padding: 14px 16px 10px;
}

.ranking__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 10px;
}

.ranking__heading h2 {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
}

.ranking__tabs {
  display: inline-flex;
  align-items: center;
  gap: 14px;
}

.ranking__tab {
  position: relative;
  padding: 0 0 4px;
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
  font-weight: 600;
  transition: color var(--transition-fast);
}

.ranking__tab:hover {
  color: var(--color-text);
}

.ranking__tab[aria-selected='true'] {
  color: var(--color-text);
  font-weight: 700;
}

.ranking__tab[aria-selected='true']::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  border-radius: 1px;
  background: var(--color-brand);
}

.ranking__heading a {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  white-space: nowrap;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  font-weight: 500;
}

.ranking__heading a:hover {
  color: var(--color-brand);
}

.ranking ul {
  list-style: none;
  margin: 2px 0 0;
  padding: 0;
  display: grid;
  gap: 2px;
}

.ranking__task,
.ranking__post {
  margin-inline: -8px;
  padding: 8px 8px;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast);
}

.ranking__task:hover,
.ranking__post:hover {
  background: var(--color-surface-hover);
}

.ranking__task {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.ranking__task-main {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.ranking__post {
  display: grid;
  grid-template-columns: 18px minmax(0, 1fr) auto;
  align-items: baseline;
  gap: 8px;
}

.ranking__index {
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
  font-weight: 700;
  color: var(--color-text-muted);
  text-align: center;
}

.ranking__index.is-top {
  color: var(--color-brand);
}

.ranking__title {
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ranking li a:hover .ranking__title {
  color: var(--color-brand);
}

.ranking__sub,
.ranking small {
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  white-space: nowrap;
}

.ranking p {
  margin: 10px 0 8px;
  font-size: var(--font-size-sm);
}
</style>
