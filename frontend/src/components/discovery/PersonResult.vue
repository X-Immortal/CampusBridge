<script setup lang="ts">
import { computed } from 'vue'
import { BadgeCheck, Check, Plus } from '@lucide/vue'
import { followUser, unfollowUser } from '@/api/account'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import SearchText from './SearchText.vue'

const props = defineProps<{ person: Schema<'UserSearchView'>; featured: boolean }>()
const emit = defineEmits<{ follow: [person: Schema<'UserSearchView'>] }>()
const session = useSessionStore()
const search = useDiscoverySearch()
const { busy, run } = useAction()
const following = computed(() => !!props.person.followedByCurrentUser)

async function toggleFollow() {
  const id = props.person.userId
  if (!id || id === session.identity?.id) return
  const action = following.value ? unfollowUser : followUser
  const updated = { ...props.person, followedByCurrentUser: !following.value }
  if (await run(() => action(id))) emit('follow', updated)
}
</script>

<template>
  <article v-if="person.userId" class="person" :class="{ featured }">
    <router-link :to="{ name: 'user-profile', params: { userId: person.userId } }" class="identity">
      <UserAvatar size="lg" :src="person.avatarUrl" :name="person.nickname" />
      <strong :title="person.nickname">
        <span class="nickname"><SearchText :text="person.nickname ?? '同学'" :keyword="search.keyword" /></span>
        <span v-if="person.verified" class="verified" aria-label="已实名" title="已实名">
          <BadgeCheck :size="15" aria-hidden="true" /><span v-if="featured">已实名</span>
        </span>
      </strong>
    </router-link>
    <div v-if="person.userId !== session.identity?.id" class="actions">
      <el-button :type="following ? 'info' : 'primary'" :plain="!following" :text="following" :bg="following"
        :loading="busy" :aria-pressed="following" @click="toggleFollow">
        <Check v-if="following" :size="14" /><Plus v-else :size="14" />
        {{ following ? '已关注' : '关注' }}
      </el-button>
      <ChatStartButton :peer-id="person.userId">私聊</ChatStartButton>
    </div>
    <div v-if="person.campus || person.college || person.bio" class="profile">
      <span v-if="person.campus || person.college" :title="person.college" class="muted">
        {{ [person.campus && person.campus + '校区', person.college].filter(Boolean).join(' · ') }}
      </span>
      <span v-if="person.bio" :title="person.bio">{{ person.bio }}</span>
    </div>
  </article>
</template>

<style scoped>
.person {
  --face: 56px;
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-content: center;
  column-gap: 14px;
  row-gap: 3px;
  min-height: calc(var(--face) + 40px);
  padding: 18px 0 18px calc(var(--face) + 14px);
  border-bottom: 1px solid var(--color-border-soft);
}
.featured { --face: 70px; padding-block: 26px; min-height: calc(var(--face) + 52px); }
.identity { align-self: center; min-width: 0; max-width: 100%; line-height: 1.5; }
.identity .user-avatar {
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: var(--face);
  height: var(--face);
}
.identity:hover, .identity :deep(mark) { color: var(--color-brand); background: transparent; }
.identity strong { display: flex; align-items: center; font-size: 1.05rem; }
.nickname { min-width: 0; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.featured strong { font-size: 1.15rem; }
.verified {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-left: 6px;
  flex: none;
  font-size: var(--font-size-xs);
  font-weight: 400;
  color: var(--color-success-text);
}
.profile { display: grid; min-width: 0; gap: 3px; font-size: var(--font-size-sm); line-height: 1.55; grid-column: 1; }
.profile span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.actions { grid-column: 2; grid-row: 1 / 3; align-self: center; display: flex; gap: 8px; }
.actions .el-button { margin: 0; padding-inline: 11px; font-size: var(--font-size-sm); }
.actions :deep(.el-button span) { gap: 3px; }
@media (max-width: 600px) {
  .person {
    --face: 44px;
    min-height: 74px;
    padding: 13px 0 13px calc(var(--face) + 10px);
    column-gap: 6px;
  }
  .identity .user-avatar { top: 14px; transform: none; font-size: 1rem; }
  .identity strong { font-size: var(--font-size-base); }
  .verified span, .actions :deep(.el-button > span > svg) { display: none; }
  .actions { grid-row: 1; gap: 6px; }
  .actions .el-button { height: 28px; padding: 0 7px; font-size: var(--font-size-xs); }
  .profile { grid-column: 1 / -1; font-size: var(--font-size-xs); }
}
</style>
