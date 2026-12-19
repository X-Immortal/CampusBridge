<script setup lang="ts">
import { watch } from 'vue'
import { useRouter } from 'vue-router'
import { BadgeCheck, CircleHelp, Star } from '@lucide/vue'
import { listUserReviews } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { type ProfileReviewSummary, useProfileScroll } from '@/composables/profile'
import { taskRoles } from '@/constants/task'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{
  userId: number
  nickname?: string
  summary?: ProfileReviewSummary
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
    <section v-if="summary" class="cooperation tabular" aria-label="合作记录">
      <div v-if="summary.averageRating" class="average">
        <strong>
          <Star :size="17" fill="currentColor" aria-hidden="true" />
          <span class="sr-only">平均评分</span>{{ summary.averageRating }}
        </strong>
        <span>{{ summary.reviewCount }} 条评价</span>
      </div>
      <div class="roles">
        <div v-for="record in summary.roles" :key="record.role" class="role">
          <div class="role-heading">
            <h3>{{ record.role }}</h3>
            <span>完成 {{ record.completed }} 次</span>
          </div>
          <div class="role-reviews">
            <span>{{ record.reviews || !summary.reviewCount ? record.reviews + ' 条评价' : '暂无评价' }}</span>
            <span v-if="record.positiveRate">好评率 {{ record.positiveRate }}</span>
          </div>
          <el-popover trigger="click" :width="236" content="仅统计经平台终局裁决认定该用户违约的任务。">
            <template #reference>
              <button
                type="button" class="breach-note"
                :aria-label="`${record.role}平台认定违约 ${record.breaches} 次，查看统计说明`"
              >
                平台认定违约 {{ record.breaches }} 次<CircleHelp :size="14" aria-hidden="true" />
              </button>
            </template>
          </el-popover>
        </div>
      </div>
    </section>
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无评价" @retry="reload">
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
            <el-rate :model-value="item.rating ?? 0" disabled :disabled-void-icon="Star" :aria-label="item.rating + ' 星'" />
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
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" layout="prev, pager, next" :pager-count="5" />
  </div>
</template>

<style scoped>
.cooperation {
  display: flex;
  align-items: center;
  gap: 28px;
  padding: 21px 0;
  border-bottom: 1px solid var(--color-border-soft);
  font-size: 13px;
  line-height: 1.7;
  color: var(--color-text-secondary);
}
.average { display: grid; justify-items: center; gap: 3px; min-width: 92px; color: var(--color-text-muted); }
.average strong {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 29px;
  line-height: 1.16;
  letter-spacing: -0.04em;
  color: var(--color-text);
}
.average svg { color: var(--color-gold); }
.roles {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
  flex: 1;
  min-width: 0;
}
.average + .roles { border-left: 1px solid var(--color-border-soft); padding-left: 28px; }
.role { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; }
.role + .role { border-left: 1px solid var(--color-border-soft); padding-left: 23px; }
.role-heading, .role-reviews { display: flex; align-items: baseline; flex-wrap: wrap; gap: 0 12px; }
.role-heading h3 { font-size: 14px; margin: 0; color: var(--color-text); }
.role-reviews span + span::before { content: '·'; margin-right: 10px; color: var(--color-text-muted); }
.breach-note {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  background: none;
  border: 0;
  margin-top: auto;
  padding: 0;
  color: var(--color-text-muted);
  font: inherit;
  font-size: var(--font-size-xs);
  cursor: pointer;
  position: relative;
}
.breach-note svg { flex: none; }
.breach-note::after { content: ''; position: absolute; inset: -6px -3px; }
.breach-note:hover { color: var(--color-brand); }

.review-row {
  display: grid;
  gap: 9px;
  padding: 19px 0;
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
  --el-rate-disabled-void-color: var(--color-text-muted);
  --el-rate-icon-size: 16px;
  --el-rate-icon-margin: 4px;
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
  text-wrap: pretty;
}
.review-row__task .muted { font-size: inherit; }

.task-link { color: var(--color-brand); }
.task-link:hover { text-decoration: underline; }

.review-row__comment {
  margin: 0;
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 1.72;
}

@media (max-width: 700px) {
  .cooperation { display: grid; gap: 13px; padding: 16px 0; }
  .average { display: flex; align-items: center; gap: 12px; }
  .average strong { font-size: 23px; }
  .average + .roles { padding-left: 0; border: 0; }
  .role + .role { padding-left: 16px; }
  .review-row__comment { font-size: 14px; }
}
@media (max-width: 545px) {
  .cooperation { font-size: 12px; }
  .roles { gap: 10px; }
  .role + .role { padding-left: 10px; }
  .role-heading, .role-reviews { column-gap: 8px; }
  .role-heading h3 { font-size: 13px; }
  .role-reviews span + span::before { content: none; }
  .review-row__meta { flex-direction: column; align-items: flex-start; }
  .review-row__meta .actions { gap: 5px; }
  .review-row :deep(.el-rate) { --el-rate-icon-margin: 2px; --el-rate-icon-size: 14px; }
}
@media (max-width: 420px) {
  .profile-list :deep(.el-pagination) { justify-content: center; }
  .profile-list :deep(.el-pagination :is(button, .el-pager li)) {
    margin-inline: 1px;
    padding-inline: 2px;
    min-width: 28px;
    font-size: 12px;
  }
}
@media (pointer: coarse) {
  .breach-note::after { inset-block: -12px; }
}
</style>
