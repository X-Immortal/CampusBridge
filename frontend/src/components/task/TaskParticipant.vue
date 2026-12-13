<script setup lang="ts">
import { useRoute } from 'vue-router'
import { BadgeCheck, Star } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { creditLevels } from '@/constants/account'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const route = useRoute()
defineProps<{ role?: 'REQUESTER' | 'PROVIDER' | 'APPLICANT'; userId?: number; name?: string; avatarUrl?: string | null; reputation?: Schema<'PublicReputation'> }>()
</script>

<template>
  <div v-if="userId" class="participant-card">
    <ChatAvatar v-if="role" :src="avatarUrl" :name="name" :user-id="userId" />
    <UserAvatar v-else :src="avatarUrl" :name="name || `用户 ${userId}`" size="sm" />
    <div class="participant-card__body">
      <div class="participant-card__head">
        <router-link class="link-title" :to="{ name: route.meta.admin ? 'admin-user' : 'user-profile', params: { userId } }">
          {{ name || `用户 ${userId}` }}
        </router-link>
        <span v-if="role && role !== 'APPLICANT'" class="muted">{{ role === 'REQUESTER' ? '发布者' : '接单者' }}</span>
        <span v-if="reputation?.verified" class="verified-chip">
          <BadgeCheck :size="13" aria-hidden="true" />
          已实名
        </span>
        <DisplayLabel v-if="!role" :value="reputation?.creditLevel" :labels="creditLevels" :dot="false" />
        <span v-if="reputation?.creditScore !== undefined" class="credit-num tabular">
          信用 {{ reputation.creditScore }} 分
        </span>
      </div>
      <div v-if="reputation?.reviewSummary" class="participant-card__stats tabular">
        <span class="star-stat">
          <Star :size="12" aria-hidden="true" />
          {{ reputation.reviewSummary.averageRating ? reputation.reviewSummary.averageRating.toFixed(1) + ' 分' : '暂无评价' }}
        </span>
        <span v-if="!role || role === 'REQUESTER'">
          完成发单 {{ reputation.reviewSummary.requesterCompletedCount ?? 0 }} 次
          <template v-if="reputation.reviewSummary.requesterReviewCount">
            · {{ Math.round((reputation.reviewSummary.requesterPositiveRate ?? 0) * 100) }}% 好评<template v-if="!role">（{{ reputation.reviewSummary.requesterReviewCount }} 条）</template>
          </template>
        </span>
        <span v-if="role !== 'REQUESTER'">
          完成接单 {{ reputation.reviewSummary.providerCompletedCount ?? 0 }} 次
          <template v-if="reputation.reviewSummary.providerReviewCount">
            · {{ Math.round((reputation.reviewSummary.providerPositiveRate ?? 0) * 100) }}% 好评<template v-if="!role">（{{ reputation.reviewSummary.providerReviewCount }} 条）</template>
          </template>
        </span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.participant-card {
  overflow-wrap: anywhere;
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.participant-card__body {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.participant-card__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.verified-chip {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-success-text);
}

.credit-num {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  font-weight: 500;
}

.participant-card__stats {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 10px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.star-stat {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--color-gold);
  font-weight: 600;
}
</style>
