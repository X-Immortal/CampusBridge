<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { ref, watch } from 'vue'
import { ArrowLeftRight, BadgeCheck } from '@lucide/vue'
import { listUserFollowers, listUserFollowing } from '@/api/account'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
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
  if (page.value === 1) void reload()
  else page.value = 1
}, { immediate: true })
watch(page, reload)
refreshOnChange(change => change.kind === 'follow', reload)
</script>

<template>
  <div class="stack people-list">
    <LoadState skeleton="people"
      :loading="loading && !data"
      :error="error"
      :empty="!data?.items?.length"
      :empty-text="kind === 'following' ? '还没有关注任何人' : '还没有粉丝'"
      @retry="reload"
    >
      <div v-for="item in data?.items" :key="item.userId" class="person">
        <BrowseLink
          class="follow-card"
          :to="{ name: 'user-profile', params: { userId: item.userId } }"
        >
          <UserAvatar :src="item.avatarUrl" :name="item.nickname" size="md" />
          <div class="follow-card__info">
            <div class="follow-card__top">
              <strong class="follow-card__name">{{ item.nickname || '校园用户' }}</strong>
              <BadgeCheck v-if="item.verified" :size="14" class="follow-card__verified" aria-label="已实名" />
              <span v-if="item.mutualFollow" class="cb-badge cb-badge--brand follow-card__mutual">
                <ArrowLeftRight :size="11" aria-hidden="true" />
                互相关注
              </span>
            </div>
            <time v-if="item.followedAt" :datetime="item.followedAt" :data-tip="formatDateTime(item.followedAt)" class="muted tabular follow-card__time">
              {{ formatRelativeTime(item.followedAt) }} 关注
            </time>
          </div>
        </BrowseLink>
        <ChatStartButton :peer-id="item.userId" size="small" />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.people-list { max-height: 60dvh; overflow-y: auto; gap: 0; }
.person, .follow-card { display: flex; gap: 12px; align-items: center; }
.person { padding: 12px 4px; }
.person + .person { border-top: 1px solid var(--color-border-soft); }
.follow-card { min-width: 0; flex: 1; }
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
</style>
