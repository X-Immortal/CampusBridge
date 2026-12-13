<script setup lang="ts">
import { computed } from 'vue'
import { BadgeCheck, Star } from '@lucide/vue'
import type { Schema } from '@/api/types'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const props = defineProps<{
  role: 'REQUESTER' | 'PROVIDER' | 'APPLICANT'
  userId?: number
  name?: string
  avatarUrl?: string | null
  reputation?: Schema<'PublicReputation'>
  publicTask?: boolean
  note?: string
}>()
const summary = computed(() => props.reputation?.reviewSummary)
const requester = computed(() => props.role === 'REQUESTER')
const completed = computed(() => requester.value ? summary.value?.requesterCompletedCount : summary.value?.providerCompletedCount)
const ratings = computed(() => requester.value ? summary.value?.requesterReviewCount : summary.value?.providerReviewCount)
const positiveRate = computed(() => requester.value ? summary.value?.requesterPositiveRate : summary.value?.providerPositiveRate)
</script>

<template>
  <div v-if="userId" class="byline">
    <router-link :to="{ name: 'user-profile', params: { userId } }" class="identity">
      <UserAvatar v-if="publicTask" :name="name" :src="avatarUrl" />
      <ChatAvatar v-else :src="avatarUrl" :user-id="userId" :name="name" />
      <div>
        <div class="name">
          <strong>{{ name || '用户 ' + userId }}</strong>
          <BadgeCheck v-if="reputation?.verified" :size="14" aria-label="已实名" role="img"><title>已实名</title></BadgeCheck>
          <span v-if="role !== 'APPLICANT'">{{ requester ? '发布者' : '接单者' }}</span>
          <span v-if="note">{{ note }}</span>
        </div>
        <div v-if="reputation" class="stats tabular">
          <span v-if="reputation.creditScore != null">信用 {{ reputation.creditScore }} 分</span>
          <span v-if="completed">完成{{ requester ? '发单' : '接单' }} {{ completed }} 次</span>
          <span v-if="ratings && positiveRate != null">{{ Math.round(positiveRate * 100) }}% 好评</span>
          <span v-else-if="summary?.averageRating" class="rating"><Star :size="12" />{{ summary.averageRating.toFixed(1) }}</span>
        </div>
      </div>
    </router-link>
    <div v-if="$slots.default" class="actions"><slot /></div>
  </div>
</template>

<style scoped>
.byline, .identity, .name, .stats, .rating { display: flex; align-items: center; }
.byline { gap: 10px 16px; justify-content: space-between; }
.identity { min-width: 0; gap: 12px; color: var(--color-text); }
.identity > div { min-width: 0; }
.name, .stats { flex-wrap: wrap; color: var(--color-text-muted); font-size: var(--font-size-xs); gap: 2px 8px; }
.name strong { font-size: var(--font-size-base); font-weight: 650; color: var(--color-text); }
.name svg { margin-left: -4px; }
.identity:hover strong, .name svg { color: var(--color-brand); }
.stats { gap: 2px 12px; margin-top: 2px; }
.stats:empty { display: none; }
.rating { gap: 4px; color: var(--color-gold); }
.actions { flex: none; }
@media (max-width: 640px) {
  .byline { --chat-avatar-size: 36px; }
  .identity { gap: 9px; }
  .stats { gap: 0 8px; }
  .actions { gap: 6px; }
}
</style>
