<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { useRoute } from 'vue-router'
import { BadgeCheck } from '@lucide/vue'
import type { Schema } from '@/api/types'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const route = useRoute()
defineProps<{
  userId?: string
  name?: string | null
  avatarUrl?: string | null
  verified?: boolean
  reputation?: Schema<'TaskReputation'> | null
}>()
</script>

<template>
  <div v-if="userId" class="participant-card">
    <UserAvatar :src="avatarUrl" :name="name || `用户 ${userId}`" size="sm" />
    <div class="participant-card__body">
      <div class="participant-card__head">
        <BrowseLink class="link-title" :to="{ name: route.meta.admin ? 'admin-user' : 'user-profile', params: { userId } }">
          {{ name || `用户 ${userId}` }}
        </BrowseLink>
        <span v-if="verified || reputation?.verified" class="verified-chip">
          <BadgeCheck :size="13" aria-hidden="true" />
          已实名
        </span>
      </div>
      <div v-if="reputation" class="participant-card__stats tabular">
        <span v-if="reputation.completedCount != null">已完成 {{ reputation.completedCount }} 项任务</span>
        <span v-if="reputation.reviewCount">{{ Math.round(reputation.positiveRate * 100) }}% 好评（{{ reputation.reviewCount }} 条评价）</span>
        <span v-else-if="reputation.reviewCount === 0">暂无评价</span>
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

.participant-card__stats {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 10px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

</style>
