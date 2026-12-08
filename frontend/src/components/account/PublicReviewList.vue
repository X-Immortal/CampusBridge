<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { BadgeCheck } from '@lucide/vue'
import { listUserReviews } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { fulfillmentRoles } from '@/constants/task'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const router = useRouter()
const page = ref(1)
const { data, loading, error, load } = useRequest<Result<'list'>>()
const reload = () => load(() => listUserReviews(props.userId, { page: page.value, size: 10 }))
watch([() => props.userId, page], reload, { immediate: true })
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无收到的履约评价" @retry="reload">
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
                <span class="muted tabular">{{ formatDateTime(item.createdAt) }}</span>
              </div>
            </div>
            <el-rate :model-value="item.rating ?? 0" disabled show-score />
          </div>

          <p v-if="item.taskTitle" class="review-row__task">
            <router-link v-if="item.taskId && router.hasRoute('task-detail')" class="action-link" :to="{ name: 'task-detail', params: { taskId: item.taskId } }">
              {{ item.taskTitle }}
            </router-link>
            <span v-else>{{ item.taskTitle }}</span>
            <span v-if="item.revieweeRole" class="muted"> · 作为{{ fulfillmentRoles[item.revieweeRole] }}</span>
          </p>

          <p v-if="item.comment" class="preserve-lines review-row__comment">{{ item.comment }}</p>
        </article>
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.review-list {
  display: grid;
}

.review-row {
  display: grid;
  gap: 10px;
  padding: 16px 0;
}

.review-row:first-child {
  padding-top: 4px;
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
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.review-row__meta {
  display: grid;
  gap: 2px;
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

.review-row__comment {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  line-height: 1.65;
}
</style>
