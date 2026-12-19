<script setup lang="ts">
import { watch } from 'vue'
import { useRouter } from 'vue-router'
import { BadgeCheck, CircleHelp, Star } from '@lucide/vue'
import { listUserReviews } from '@/api/account'
import type { Result, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { cooperationRows, useProfileScroll } from '@/composables/profile'
import { taskRoles } from '@/constants/task'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{
  userId: number
  nickname?: string
  summary?: Schema<'ReviewSummary'>
  isSelf: boolean
}>()
const router = useRouter()
const page = defineModel<number>('page', { required: true })
const { data, loading, error, load } = useRequest<Result<'list'>>()
const reload = () => load(() => listUserReviews(props.userId, { page: page.value, size: 10 }))
watch([() => props.userId, page], reload, { immediate: true })
useProfileScroll(loading)
</script>

<template>
  <div class="profile-list">
    <div v-if="isSelf && summary?.averageRating" class="average">
      <Star :size="15" fill="currentColor" aria-hidden="true" />平均评分 {{ summary.averageRating.toFixed(1) }}
    </div>
    <table v-if="summary" class="cooperation tabular" aria-label="合作记录">
      <thead>
        <tr>
          <th scope="col">角色</th>
          <th scope="col">完成</th>
          <th scope="col">评价</th>
          <th scope="col">好评率</th>
          <th scope="col">
            <el-popover trigger="click" :width="236" content="仅统计经平台终局裁决认定该用户违约的任务。">
              <template #reference>
                <button type="button" class="breach-note" aria-label="平台认定违约统计说明">
                  平台认定违约<CircleHelp :size="15" aria-hidden="true" />
                </button>
              </template>
            </el-popover>
          </th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in cooperationRows(summary)" :key="row.role">
          <th scope="row">{{ row.role }}</th>
          <td>{{ row.completed }} 次</td>
          <td>{{ row.reviews ? row.reviews + ' 条' : '暂无评价' }}</td>
          <td>{{ row.positive }}</td>
          <td>{{ row.breaches }} 次</td>
        </tr>
      </tbody>
    </table>
    <LoadState :loading="loading" :error="error" :empty="!summary && !data?.items?.length" empty-text="暂无评价" @retry="reload">
      <div class="review-list">
        <article v-for="item in data?.items" :key="item.id" class="review-row">
          <div class="review-row__top">
            <div class="review-row__author">
              <UserAvatar :src="item.reviewerAvatarUrl" :name="item.reviewerNickname" size="sm" />
              <div class="review-row__meta">
                <div class="actions">
                  <router-link v-if="item.reviewerId" class="link-title" :to="{ name: 'user-profile', params: { userId: item.reviewerId } }">
                    {{ item.reviewerNickname || '同学' }}
                  </router-link>
                  <strong v-else>{{ item.reviewerNickname || '同学' }}</strong>
                  <span v-if="item.reviewerVerified" class="verified-chip">
                    <BadgeCheck :size="13" aria-hidden="true" />
                    已实名
                  </span>
                </div>
                <time v-if="item.createdAt" class="muted tabular" :datetime="item.createdAt" :title="formatDateTime(item.createdAt)">
                  {{ formatRelativeTime(item.createdAt) }}
                </time>
              </div>
            </div>
            <el-rate :model-value="item.rating ?? 0" disabled :aria-label="item.rating + ' 星'" />
          </div>

          <p v-if="item.comment" class="preserve-lines review-row__comment">{{ item.comment }}</p>
          <p v-if="item.taskTitle || item.revieweeRole" class="review-row__task">
            <span v-if="item.revieweeRole" class="muted">{{ nickname }}作为{{ taskRoles[item.revieweeRole] }}{{ item.taskTitle ? ' · ' : '' }}</span>
            <router-link v-if="item.taskId && router.hasRoute('task-detail')" class="task-link" :to="{ name: 'task-detail', params: { taskId: item.taskId } }">
              {{ item.taskTitle }}
            </router-link>
            <span v-else>{{ item.taskTitle }}</span>
          </p>
        </article>
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.average { margin-top: 14px; display: flex; align-items: center; gap: 6px; font-size: 14px; }
.average svg { color: var(--color-gold); }
.cooperation {
  width: 100%;
  border-collapse: collapse;
  margin: 14px 0 6px;
  font-size: 13px;
}
.cooperation :is(td, th) {
  height: 39px;
  padding: 0 8px;
  text-align: right;
  border-bottom: 1px solid var(--color-border-soft);
}
.cooperation th:first-child { text-align: left; }
.cooperation thead th {
  font-size: 12px;
  font-weight: 400;
  color: var(--color-text-muted);
  background: var(--color-surface-subtle);
}
.breach-note {
  display: inline-flex;
  gap: 3px;
  align-items: center;
  background: none;
  border: 0;
  padding: 6px 0;
  color: inherit;
  font: inherit;
  cursor: pointer;
}
.breach-note:hover { color: var(--color-brand); }
@media (max-width: 440px) {
  .cooperation { font-size: 12px; }
  .cooperation :is(td, th) { padding: 0 2px; }
  .breach-note { gap: 1px; }
}

.review-row {
  display: grid;
  gap: 10px;
  padding: 16px 0;
}

.review-row + .review-row {
  border-top: 1px solid var(--color-border-soft);
}

.review-row__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.review-row__author {
  display: flex;
  flex: 1;
  min-width: 0;
  align-items: center;
  gap: 10px;
}

.review-row__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 2px 10px;
  font-size: 14px;
}
.review-row__meta > .muted { font-size: 12px; }
.review-row :deep(.el-rate) {
  --el-rate-fill-color: var(--color-gold);
  --el-rate-icon-size: 16px;
}

.verified-chip {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-success-text);
}

.review-row__task {
  margin: 0;
  font-size: var(--font-size-xs);
}

.task-link { color: var(--color-brand); }
.task-link:hover { text-decoration: underline; }

.review-row__comment {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 14px;
  line-height: 1.65;
}
</style>
