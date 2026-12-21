<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed } from 'vue'
import { BadgeCheck } from '@lucide/vue'
import type { Schema } from '@/api/types'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const props = defineProps<{
  role: 'REQUESTER' | 'PROVIDER' | 'APPLICANT'
  userId?: number
  name?: string
  avatarUrl?: string | null
  reputation?: Schema<'TaskReputation'>
  publicTask?: boolean
  note?: string
}>()
const requester = computed(() => props.role === 'REQUESTER')
</script>

<template>
  <div v-if="userId" class="byline">
    <BrowseLink :to="{ name: 'user-profile', params: { userId } }" class="identity">
      <UserAvatar v-if="publicTask" :name="name" :src="avatarUrl" />
      <ChatAvatar v-else :src="avatarUrl" :user-id="userId" :name="name" />
      <div>
        <div class="name">
          <strong>{{ name || '用户 ' + userId }}</strong>
          <BadgeCheck v-if="reputation?.verified" :size="14" aria-label="已实名" role="img"><title>已实名</title></BadgeCheck>
          <span v-if="role !== 'APPLICANT'">{{ requester ? '发布人' : '接单人' }}</span>
          <span v-if="note">{{ note }}</span>
        </div>
        <div v-if="reputation" class="stats tabular">
          <span v-if="requester">发布的任务中有 {{ reputation.completedCount ?? 0 }} 项已完成</span>
          <span v-else>已完成 {{ reputation.completedCount ?? 0 }} 项任务</span>
          <span v-if="reputation.reviewCount">{{ Math.round((reputation.positiveRate ?? 0) * 100) }}% 好评（{{ reputation.reviewCount }} 条评价）</span>
          <span v-else>暂无评价</span>
        </div>
      </div>
    </BrowseLink>
    <div v-if="$slots.default" class="actions"><slot /></div>
  </div>
</template>

<style scoped>
.byline, .identity, .name, .stats { display: flex; align-items: center; }
.byline { gap: 10px 16px; justify-content: space-between; }
.identity { min-width: 0; gap: 12px; color: var(--color-text); }
.identity > div { min-width: 0; }
.name, .stats { flex-wrap: wrap; color: var(--color-text-muted); font-size: var(--font-size-xs); gap: 2px 8px; }
.name strong { font-size: var(--font-size-base); font-weight: 650; color: var(--color-text); }
.name svg { margin-left: -4px; }
.identity:hover strong, .name svg { color: var(--color-brand); }
.stats { gap: 2px 12px; margin-top: 2px; }
.stats:empty { display: none; }
.actions { flex: none; }
@media (max-width: 640px) {
  .byline { --chat-avatar-size: 36px; }
  .identity { gap: 9px; }
  .stats { gap: 0 8px; }
  .actions { gap: 6px; }
}
</style>
