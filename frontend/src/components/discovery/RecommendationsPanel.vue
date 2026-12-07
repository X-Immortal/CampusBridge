<script setup lang="ts">
import { useRouter } from 'vue-router'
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
    <div class="card-grid">
      <el-card>
        <h2 class="section-title">最新任务</h2>
        <el-empty v-if="!data?.latestTasks?.length" description="暂无招募中的任务" />
        <ul v-else class="discovery-list">
          <li v-for="item in data.latestTasks" :key="item.id">
            <div class="actions">
              <router-link v-if="item.id && router.hasRoute('task-detail')" :to="{ name: 'task-detail', params: { taskId: item.id } }">{{ item.title }}</router-link>
              <strong v-else>{{ item.title }}</strong>
              <DisplayLabel :value="item.category" :labels="taskCategories" />
            </div>
            <span class="muted">{{ [item.campus, item.rewardType === 'POINTS' ? `${item.rewardAmount} 积分` : item.rewardType && rewardTypes[item.rewardType], item.deadline && `截止 ${formatDateTime(item.deadline)}`].filter(Boolean).join(' · ') }}</span>
          </li>
        </ul>
      </el-card>
      <el-card>
        <h2 class="section-title">热门帖子</h2>
        <el-empty v-if="!data?.hotPosts?.length" description="暂无热门帖子" />
        <ul v-else class="discovery-list">
          <li v-for="item in data.hotPosts" :key="item.id">
            <div class="actions">
              <router-link v-if="item.id && router.hasRoute('post-detail')" :to="{ name: 'post-detail', params: { postId: item.id } }">{{ item.title }}</router-link>
              <strong v-else>{{ item.title }}</strong>
              <DisplayLabel :value="item.category" :labels="postCategories" />
            </div>
            <span class="muted">{{ item.authorName }} · {{ item.replyCount ?? 0 }} 回复 · {{ item.likeCount ?? 0 }} 赞</span>
          </li>
        </ul>
      </el-card>
    </div>
  </LoadState>
</template>

<style scoped>
.discovery-list { list-style: none; padding: 0; margin: 0; display: grid; gap: 14px; }
.discovery-list li + li { border-top: 1px solid var(--color-border); padding-top: 14px; }
</style>
