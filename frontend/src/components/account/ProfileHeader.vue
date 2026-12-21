<script setup lang="ts">
import { announceChange } from '@/composables/tabChanges'
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowLeftRight, BadgeCheck, Flag, MapPin, MoreHorizontal, Pencil, ShieldBan, UserCheck, UserPlus } from '@lucide/vue'
import { followUser, unfollowUser } from '@/api/account'
import { blockUser, checkBlock, unblockUser } from '@/api/chat'
import type { Result } from '@/api/types'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import ProfileLandscape from './ProfileLandscape.vue'

const props = defineProps<{ userId: number; profile: Result<'getUserHomepage'>; isSelf: boolean }>()
const emit = defineEmits<{ refresh: []; people: [kind: 'following' | 'followers'] }>()
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const { busy, run } = useAction()
const blocked = ref(false)
const reportRef = ref<InstanceType<typeof ReportButton>>()

async function refreshBlock() {
  if (!session.identity || props.isSelf) {
    blocked.value = false
    return
  }
  try {
    blocked.value = Boolean((await checkBlock(props.userId)).blocked)
  } catch {
    blocked.value = false
  }
}

async function toggleFollow() {
  if (!session.identity) {
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (props.isSelf) return
  const userId = props.userId
  const currentlyFollowing = Boolean(props.profile.followedByCurrentUser)
  const ok = await run(async () => {
    if (currentlyFollowing) await unfollowUser(userId)
    else await followUser(userId)
    announceChange({ kind: 'follow', userId, following: !currentlyFollowing })
  })
  if (ok) emit('refresh')
}

async function toggleBlock() {
  if (!session.identity || props.isSelf) return
  if (!blocked.value) {
    const confirmed = await ElMessageBox.confirm('你们将无法互发私信，已有的关注关系也会解除。', props.profile.nickname ? `拉黑「${props.profile.nickname}」？` : '拉黑这位同学？', {
      confirmButtonText: '确认拉黑', cancelButtonText: '取消', type: 'warning'
    }).then(() => true, () => false)
    if (!confirmed) return
  }
  const ok = await run(async () => {
    if (blocked.value) {
      await unblockUser(props.userId)
      blocked.value = false
    } else {
      const result = await blockUser(props.userId)
      blocked.value = Boolean(result.blocked)
      if (blocked.value) announceChange({ kind: 'follow', userId: props.userId, following: false })
    }
  }, blocked.value ? '已解除拉黑' : '已拉黑该用户')
  if (ok) emit('refresh')
}

function handleMoreCommand(command: string) {
  if (command === 'block') void toggleBlock()
  else if (command === 'report') reportRef.value?.open()
}

onMounted(refreshBlock)
</script>

<template>
  <header class="profile-hero">
    <ProfileLandscape class="landscape" />
    <UserAvatar class="portrait" :src="profile.avatarUrl" :name="profile.nickname" size="lg" preview />
    <div class="identity">
      <div class="headline">
        <div class="name">
          <h1>{{ profile.nickname || '校园用户' }}</h1>
          <span v-if="profile.verified" class="verified" aria-label="已实名">
            <BadgeCheck :size="16" aria-hidden="true" /><span>已实名</span>
          </span>
          <span v-if="blocked" class="cb-badge cb-badge--danger">已拉黑</span>
        </div>
        <div class="relations tabular">
          <button type="button" @click="emit('people', 'following')"><b>{{ profile.followingCount ?? 0 }}</b> 关注</button>
          <button type="button" @click="emit('people', 'followers')"><b>{{ profile.followerCount ?? 0 }}</b> 粉丝</button>
        </div>
      </div>
      <div v-if="profile.campus || profile.college" class="campus">
        <MapPin :size="14" aria-hidden="true" />
        {{ [profile.campus && profile.campus + '校区', profile.college].filter(Boolean).join(' · ') }}
      </div>
    </div>
    <p v-if="profile.bio" class="bio preserve-lines">{{ profile.bio }}</p>
    <div v-if="profile.interestTags?.length || profile.skillTags?.length" class="tags">
      <div v-if="profile.interestTags?.length">
        兴趣<span v-for="tag in profile.interestTags" :key="tag">{{ tag }}</span>
      </div>
      <div v-if="profile.skillTags?.length" class="skills">
        技能<span v-for="tag in profile.skillTags" :key="tag">{{ tag }}</span>
      </div>
    </div>

    <div class="profile-actions">
      <router-link v-if="isSelf" class="quiet-control" :to="{ name: 'account' }">
        <Pencil :size="14" aria-hidden="true" /> 编辑资料
      </router-link>
      <template v-else>
        <el-button v-if="blocked" :loading="busy" @click="toggleBlock">解除拉黑</el-button>
        <el-button
          v-else
          :type="profile.followedByCurrentUser ? 'default' : 'primary'"
          :loading="busy"
          @click="toggleFollow"
        >
          <ArrowLeftRight v-if="profile.mutualFollow" :size="14" aria-hidden="true" />
          <UserCheck v-else-if="profile.followedByCurrentUser" :size="14" aria-hidden="true" />
          <UserPlus v-else :size="14" aria-hidden="true" />
          {{ profile.mutualFollow ? '互相关注' : profile.followedByCurrentUser ? '已关注' : '关注' }}
        </el-button>

        <ChatStartButton v-if="!blocked" :peer-id="userId" />

        <el-dropdown trigger="click" placement="bottom-end" @command="handleMoreCommand">
          <el-button class="profile-more-btn" :disabled="busy" aria-label="更多操作" data-tip="更多操作">
            <MoreHorizontal :size="16" aria-hidden="true" />
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="report">
                <Flag :size="14" class="menu-item-icon" aria-hidden="true" />
                举报该用户
              </el-dropdown-item>
              <el-dropdown-item v-if="session.identity && !blocked" command="block" divided>
                <ShieldBan :size="14" class="menu-item-icon is-danger" aria-hidden="true" />
                <span class="is-danger">拉黑该用户</span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <ReportButton ref="reportRef" target-type="USER" :target-id="userId" :summary="profile.nickname" hide-trigger />
      </template>
    </div>
  </header>
</template>

<style scoped>
.profile-hero {
  position: relative;
  isolation: isolate;
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr) auto;
  grid-template-areas: "portrait identity actions" "portrait bio actions" ". tags actions";
  align-items: start;
  gap: 8px 18px;
  padding: 27px var(--profile-gutter) 14px;
  color: var(--color-text-secondary);
  border-radius: inherit;
}

.landscape {
  position: absolute;
  inset: 0 0 auto auto;
  z-index: -1;
  width: min(34%, 290px);
  height: 107px;
  color: var(--color-brand);
  background: radial-gradient(ellipse at 88% 0%, var(--color-brand-soft), transparent 77%);
  mask-image: linear-gradient(to bottom, #000 88%, transparent);
  border-top-right-radius: inherit;
  pointer-events: none;
}

.portrait { grid-area: portrait; width: 76px; height: 76px; font-size: 28px; }
.identity { grid-area: identity; display: flex; flex-direction: column; gap: 4px; }
.headline, .name, .verified, .relations, .campus, .tags, .tags > div, .profile-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}
.headline, .name, .tags, .tags > div { flex-wrap: wrap; }
.headline { column-gap: 18px; }
.name h1 { margin: 0; font-size: 22px; line-height: 1.35; font-weight: 700; color: var(--color-text); }
.verified { font-size: 12px; gap: 3px; color: var(--color-success-text); }
.campus { gap: 4px; font-size: 13px; }
.campus svg { flex: none; }
.relations { gap: 16px; }
.relations button {
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
  min-height: 28px;
}
.relations b { font-size: 14px; color: var(--color-text); }
.relations button:hover, .relations button:hover b { color: var(--color-brand); }

.bio { grid-area: bio; font-size: 14px; line-height: 1.7; margin: 0; text-wrap: pretty; }
.tags { grid-area: tags; column-gap: 14px; color: var(--color-text-muted); font-size: 12px; }
.tags > div { gap: 5px; }
.tags span {
  padding: 2px 7px;
  border-radius: 5px;
  color: var(--color-text-secondary);
  background: var(--color-surface-subtle);
}
.skills span { color: var(--color-brand); background: var(--color-brand-soft); }
.profile-actions {
  grid-area: actions;
  align-self: end;
  justify-content: flex-end;
  min-width: 216px;
  margin-top: 83px;
  gap: 8px;
}
.profile-actions :deep(.el-button), .profile-actions .quiet-control {
  margin: 0;
  padding: 0 12px;
  height: 32px;
  font-size: 13px;
}
.profile-actions :deep(.el-button > span) { gap: 4px; }
.profile-actions .profile-more-btn { padding: 0; width: 32px; }
.menu-item-icon { margin-right: 6px; }
.is-danger { color: var(--color-danger); }

@media (max-width: 800px) {
  .profile-hero { grid-template-columns: 64px minmax(0, 1fr) auto; column-gap: 14px; }
  .portrait { width: 64px; height: 64px; font-size: 23px; }
  .name h1 { font-size: 20px; }
}
@media (max-width: 690px) {
  .profile-hero {
    grid-template-columns: 58px minmax(0, 1fr);
    grid-template-areas: "portrait identity" "bio bio" "tags tags" "actions actions";
    padding-block: 20px 7px;
    column-gap: 13px;
    align-items: center;
  }
  .portrait { width: 58px; height: 58px; font-size: 22px; }
  .identity { padding-right: 32%; gap: 2px; }
  .landscape { width: 32%; height: 76px; }
  .bio { font-size: 13px; }
  .profile-actions { min-width: 0; margin-top: 4px; justify-content: flex-start; flex-wrap: wrap; }
}
@media (max-width: 570px) {
  .profile-hero { padding-top: 13px; }
  .headline { display: contents; }
  .name h1 { font-size: 18px; }
  .relations { order: 1; gap: 14px; }
  .relations button { font-size: 12px; min-height: 22px; }
  .campus { font-size: 12px; }
  .verified span { display: none; }
  .landscape { height: 61px; opacity: .87; }
}
@media (max-width: 355px) {
  .identity { padding-right: 0; }
  .landscape { display: none; }
}
</style>
