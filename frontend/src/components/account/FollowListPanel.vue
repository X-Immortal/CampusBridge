<script setup lang="ts">
import { ref, watch } from 'vue'
import { ArrowLeftRight, BadgeCheck } from '@lucide/vue'
import { listUserFollowers, listUserFollowing } from '@/api/account'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const props = defineProps<{ userId: number; kind: 'following' | 'followers' }>()
const page = ref(1)
const { data, loading, error, load } = useRequest<Schema<'PagedResultUserFollowView'>>()

const reload = () => load(() =>
  props.kind === 'following'
    ? listUserFollowing(props.userId, { page: page.value, size: 16 })
    : listUserFollowers(props.userId, { page: page.value, size: 16 })
)

watch([() => props.userId, () => props.kind], () => {
  page.value = 1
  void reload()
}, { immediate: true })
watch(page, reload)
</script>

<template>
  <div class="stack">
    <LoadState
      :loading="loading"
      :error="error"
      :empty="!data?.items?.length"
      :empty-text="kind === 'following' ? '还没有关注任何人' : '还没有粉丝'"
      @retry="reload"
    >
      <div class="follow-grid">
        <router-link
          v-for="item in data?.items"
          :key="item.userId"
          class="paper-surface follow-card"
          :to="{ name: 'user-profile', params: { userId: item.userId } }"
        >
          <UserAvatar :src="item.avatarUrl" :name="item.nickname" size="sm" />
          <div class="follow-card__info">
            <div class="follow-card__top">
              <strong class="follow-card__name">{{ item.nickname || '校园用户' }}</strong>
              <BadgeCheck v-if="item.verified" :size="14" class="follow-card__verified" aria-label="已校园实名" />
              <span v-if="item.mutualFollow" class="cb-badge cb-badge--brand follow-card__mutual">
                <ArrowLeftRight :size="11" aria-hidden="true" />
                互关
              </span>
            </div>
            <time v-if="item.followedAt" :datetime="item.followedAt" class="muted tabular follow-card__time">
              关注于 {{ formatDateTime(item.followedAt) }}
            </time>
          </div>
        </router-link>
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.follow-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.follow-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 15px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.follow-card:hover {
  border-color: var(--color-brand-border);
  box-shadow: var(--shadow-card-hover);
}

.follow-card__info {
  display: grid;
  gap: 3px;
  min-width: 0;
  flex: 1;
}

.follow-card__top {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.follow-card__name {
  font-size: var(--font-size-sm);
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.follow-card:hover .follow-card__name {
  color: var(--color-brand);
}

.follow-card__verified {
  color: var(--color-success-text);
  flex-shrink: 0;
}

.follow-card__mutual {
  padding: 1px 6px;
  font-size: 0.7rem;
  flex-shrink: 0;
}

.follow-card__time {
  font-size: var(--font-size-xs);
}

@media (max-width: 680px) {
  .follow-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
