<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  ArrowLeftRight, Bookmark, MessageSquare, BadgeCheck, ClipboardList, FileText, Flag, MapPin, MoreHorizontal,
  ChevronDown, Shield, ShieldBan, Star, UserCheck, UserPlus, Users
} from '@lucide/vue'
import { followUser, getUserHomepage, unfollowUser } from '@/api/account'
import { blockUser, checkBlock, unblockUser } from '@/api/chat'
import type { Result } from '@/api/types'
import { creditLevels } from '@/constants/account'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import MyPostsView from '@/views/community/MyPostsView.vue'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PublicPostList from '@/components/account/PublicPostList.vue'
import PublicReviewList from '@/components/account/PublicReviewList.vue'
import PublicTaskList from '@/components/account/PublicTaskList.vue'
import FollowListPanel from '@/components/account/FollowListPanel.vue'

type ProfileTab = 'marked' | 'replied' | 'posts' | 'tasks' | 'reviews' | 'following' | 'followers'

const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const props = defineProps<{ userId: number }>()
const { data: profile, loading, error, load } = useRequest<Result<'getUserHomepage'>>()
const { busy, run } = useAction()
const blocked = ref(false)
const expanded = ref(false)
const reportRef = ref<InstanceType<typeof ReportButton>>()
const isSelf = computed(() => !!session.identity && session.identity.id === props.userId)
const hasTags = computed(() => Boolean(profile.value?.interestTags?.length || profile.value?.skillTags?.length))

const navItems = computed<{ key: ProfileTab; label: string; icon: typeof FileText; count?: number }[]>(() => [
  { key: 'posts', label: '帖子', icon: FileText },
  ...(isSelf.value ? [
    { key: 'replied' as const, label: '我的回复', icon: MessageSquare },
    { key: 'marked' as const, label: '我的收藏', icon: Bookmark }
  ] : []),
  { key: 'tasks', label: '公开任务', icon: ClipboardList },
  { key: 'reviews', label: '评价', icon: Star },
  { key: 'following', label: '关注', icon: Users, count: profile.value?.followingCount ?? 0 },
  { key: 'followers', label: '粉丝', icon: UserCheck, count: profile.value?.followerCount ?? 0 }
])

const activeTab = computed<ProfileTab>({
  get: () => navItems.value.find(item => item.key === route.query.tab)?.key ?? 'posts',
  set: tab => { void router.replace({ query: { tab } }) }
})

async function refreshBlock() {
  if (!session.identity || isSelf.value) {
    blocked.value = false
    return
  }
  try {
    blocked.value = Boolean((await checkBlock(props.userId)).blocked)
  } catch {
    blocked.value = false
  }
}

async function reload() {
  profile.value = undefined
  await load(() => getUserHomepage(props.userId))
  void refreshBlock()
}

async function toggleFollow() {
  if (!session.identity) {
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (isSelf.value || !profile.value) return
  const currentlyFollowing = Boolean(profile.value.followedByCurrentUser)
  const ok = await run(async () => {
    if (currentlyFollowing) await unfollowUser(props.userId)
    else await followUser(props.userId)
  }, currentlyFollowing ? '已取消关注' : '已关注该同学')
  if (ok) await load(() => getUserHomepage(props.userId))
}

async function toggleBlock() {
  if (!session.identity || isSelf.value) return
  if (!blocked.value) {
    const confirmed = await ElMessageBox.confirm('拉黑后将解除双方关注，且无法互相发送私聊。', '拉黑该用户', {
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
    }
  }, blocked.value ? '已解除拉黑' : '已拉黑该用户')
  if (ok) await load(() => getUserHomepage(props.userId))
}

function handleMoreCommand(command: string) {
  if (command === 'block') void toggleBlock()
  else if (command === 'report') reportRef.value?.open()
}

watch([() => props.userId, () => session.identity?.id], () => {
  expanded.value = false
  void reload()
}, { immediate: true })
</script>

<template>
  <section class="browse-page">
    <LoadState :loading="loading && !profile" :error="error" @retry="reload">
      <div v-if="profile" class="profile-grid-shell">
        <aside class="browse-rail profile-nav-rail" aria-label="主页导航">
          <div class="side-panel-rail side-nav">
            <nav class="side-nav__section" aria-label="主页栏目">
              <button
                v-for="item in navItems"
                :key="item.key"
                type="button"
                class="side-nav__item profile-nav-item"
                :aria-pressed="activeTab === item.key"
                @click="activeTab = item.key"
              >
                <span class="profile-nav-item__left">
                  <component :is="item.icon" :size="16" aria-hidden="true" />
                  <span>{{ item.label }}</span>
                </span>
                <span v-if="item.count !== undefined" class="profile-nav-item__count tabular">{{ item.count }}</span>
              </button>
            </nav>
          </div>
        </aside>

        <header class="paper-surface profile-hero">
          <div class="profile-hero__top">
            <div class="profile-hero__identity">
              <UserAvatar :src="profile.avatarUrl" :name="profile.nickname" size="lg" preview />
              <div class="profile-hero__info">
                <div class="profile-hero__name-row">
                  <h1 class="profile-hero__name">{{ profile.nickname || '校园用户' }}</h1>
                  <span v-if="profile.verified" class="cb-badge cb-badge--success">
                    <BadgeCheck :size="12" aria-hidden="true" />
                    已实名
                  </span>
                  <DisplayLabel :value="profile.creditLevel" :labels="creditLevels" :dot="false" />
                  <span v-if="blocked" class="cb-badge cb-badge--danger">已拉黑</span>
                </div>

                <div v-if="profile.campus || profile.college" class="profile-hero__meta">
                  <span class="meta-item">
                    <MapPin :size="13" aria-hidden="true" />
                    {{ [profile.campus, profile.college].filter(Boolean).join(' · ') }}
                  </span>
                </div>

                <p v-if="profile.bio" class="preserve-lines profile-hero__bio">{{ profile.bio }}</p>
              </div>
            </div>

            <div class="profile-hero__actions">
              <router-link v-if="isSelf" class="quiet-control" :to="{ name: 'account' }">个人中心 · 编辑资料</router-link>
              <template v-else>
                <el-button
                  :type="profile.followedByCurrentUser ? 'default' : 'primary'"
                  :loading="busy"
                  @click="toggleFollow"
                >
                  <ArrowLeftRight v-if="profile.mutualFollow" :size="14" style="margin-right: 5px" aria-hidden="true" />
                  <UserCheck v-else-if="profile.followedByCurrentUser" :size="14" style="margin-right: 5px" aria-hidden="true" />
                  <UserPlus v-else :size="14" style="margin-right: 5px" aria-hidden="true" />
                  {{ profile.mutualFollow ? '互相关注' : profile.followedByCurrentUser ? '已关注' : '关注' }}
                </el-button>

                <ChatStartButton :peer-id="profile.userId" size="default" />

                <el-dropdown trigger="click" placement="bottom-end" @command="handleMoreCommand">
                  <el-button class="profile-more-btn" :disabled="busy" aria-label="更多操作" title="更多操作">
                    <MoreHorizontal :size="16" aria-hidden="true" />
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="report">
                        <Flag :size="14" class="menu-item-icon" aria-hidden="true" />
                        举报该用户
                      </el-dropdown-item>
                      <el-dropdown-item v-if="session.identity" command="block" divided>
                        <ShieldBan :size="14" class="menu-item-icon" :class="{ 'is-danger': !blocked }" aria-hidden="true" />
                        <span :class="{ 'is-danger': !blocked }">{{ blocked ? '解除拉黑' : '拉黑该用户' }}</span>
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>

                <ReportButton ref="reportRef" target-type="USER" :target-id="profile.userId" hide-trigger />
              </template>
            </div>
          </div>
        </header>

        <main :key="userId" class="profile-content browse-main stack">
          <MyPostsView
            v-if="isSelf && (activeTab === 'posts' || activeTab === 'marked' || activeTab === 'replied')"
            :key="activeTab"
            :board="activeTab === 'posts' ? 'mine' : activeTab"
          />
          <PublicPostList v-else-if="activeTab === 'posts'" :user-id="userId" />
          <template v-else-if="activeTab === 'tasks'">
            <router-link v-if="isSelf" class="action-link" :to="{ name: 'my-tasks' }">去我的任务查看申请与协作进度</router-link>
            <PublicTaskList :user-id="userId" />
          </template>
          <section v-else-if="activeTab === 'reviews'" class="paper-surface review-panel">
            <PublicReviewList :user-id="userId" />
          </section>
          <FollowListPanel v-else :user-id="userId" :kind="activeTab === 'followers' ? 'followers' : 'following'" />
        </main>

        <aside class="browse-rail browse-rail--trailing profile-side-rail" :class="{ expanded }" aria-label="信誉与标签">
          <button class="profile-summary" type="button" :aria-expanded="expanded" @click="expanded = !expanded">
            <span>信用 {{ profile.creditScore ?? '—' }} 分 · {{ profile.reviewSummary?.averageRating ? '评分 ' + profile.reviewSummary.averageRating.toFixed(1) : '暂无评价' }}</span>
            <span>{{ expanded ? '收起' : '履约与技能' }} <ChevronDown :size="14" aria-hidden="true" /></span>
          </button>
          <section class="paper-surface side-card tabular">
            <h2 class="side-card__title">信誉与履约</h2>
            <div class="stat-rows">
              <div v-if="profile.creditScore !== undefined" class="stat-row">
                <span class="stat-row__label">
                  <Shield :size="14" aria-hidden="true" />
                  信用分
                </span>
                <strong class="stat-row__val">{{ profile.creditScore }} <span class="muted">/ 100</span></strong>
              </div>
              <div v-if="profile.reviewSummary" class="stat-row">
                <span class="stat-row__label">
                  <Star :size="14" aria-hidden="true" />
                  综合评分
                </span>
                <strong class="stat-row__val stat-row__val--gold">{{ profile.reviewSummary.averageRating ? profile.reviewSummary.averageRating.toFixed(1) : '暂无评价' }}</strong>
              </div>
              <div v-if="profile.reviewSummary" class="stat-row">
                <span class="stat-row__label">发单完成</span>
                <span class="stat-row__val">
                  <strong>{{ profile.reviewSummary.requesterCompletedCount ?? 0 }}</strong> 次
                  <small v-if="profile.reviewSummary.requesterReviewCount">
                    · {{ Math.round((profile.reviewSummary.requesterPositiveRate ?? 0) * 100) }}% 好评（{{ profile.reviewSummary.requesterReviewCount }} 条）
                  </small>
                  <small v-else> · 0 条评价</small>
                </span>
              </div>
              <div v-if="profile.reviewSummary" class="stat-row">
                <span class="stat-row__label">接单完成</span>
                <span class="stat-row__val">
                  <strong>{{ profile.reviewSummary.providerCompletedCount ?? 0 }}</strong> 次
                  <small v-if="profile.reviewSummary.providerReviewCount">
                    · {{ Math.round((profile.reviewSummary.providerPositiveRate ?? 0) * 100) }}% 好评（{{ profile.reviewSummary.providerReviewCount }} 条）
                  </small>
                  <small v-else> · 0 条评价</small>
                </span>
              </div>
            </div>
          </section>

          <section v-if="hasTags" class="paper-surface side-card">
            <h2 class="side-card__title">兴趣与技能</h2>
            <div class="profile-tags">
              <span v-for="tag in profile.interestTags" :key="`i-${tag}`" class="cb-badge cb-badge--brand">{{ tag }}</span>
              <span v-for="tag in profile.skillTags" :key="`s-${tag}`" class="cb-badge cb-badge--neutral">{{ tag }}</span>
            </div>
          </section>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.profile-grid-shell {
  display: grid;
  align-items: start;
  column-gap: 24px;
  row-gap: 24px;
  grid-template-columns: 200px minmax(0, 760px) minmax(0, 260px);
  grid-template-areas: "nav hero side" "nav content side";
}

.profile-nav-rail { grid-area: nav; }
.profile-hero { grid-area: hero; border: 0; }
.profile-content { grid-area: content; }
.profile-side-rail { grid-area: side; }

.profile-nav-item {
  justify-content: space-between;
}

.profile-nav-item__left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.profile-nav-item__count {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.profile-nav-item[aria-pressed='true'] .profile-nav-item__count {
  color: var(--color-brand);
}

.profile-summary { display: none; }

.profile-hero {
  padding: 20px 22px;
}

.profile-hero__top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px 20px;
}

.profile-hero__identity {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  min-width: 0;
  flex: 1 1 300px;
}

.profile-hero__info {
  display: grid;
  gap: 6px;
  min-width: 0;
}

.profile-hero__name-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.profile-hero__name {
  margin: 0;
  font-size: var(--font-size-xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.25;
  overflow-wrap: anywhere;
}

.profile-hero__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 14px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.profile-hero__bio {
  margin: 2px 0 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
}

.profile-hero__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.profile-more-btn {
  padding-inline: 10px;
}

.menu-item-icon {
  margin-right: 7px;
  color: var(--color-text-muted);
}

.is-danger {
  color: var(--color-danger-text);
}

.side-card {
  display: grid;
  gap: 12px;
  padding: 16px 18px;
}

.side-card__title {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--color-text);
}

.stat-rows {
  display: grid;
  gap: 10px;
}

.stat-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  font-size: var(--font-size-sm);
}

.stat-row__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.stat-row__val {
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.stat-row__val .muted {
  font-size: var(--font-size-xs);
  font-weight: 400;
}

.stat-row__val--gold {
  color: var(--color-gold);
}

.profile-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.review-panel {
  padding: 16px 20px;
}

@media (min-width: 821px) and (max-width: 1100px) {
  .profile-grid-shell {
    grid-template-columns: 200px minmax(0, 760px);
    grid-template-areas: "nav hero" "nav side" "nav content";
  }
  .profile-side-rail {
    position: static;
    grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  }
}

@media (max-width: 820px) {
  .profile-grid-shell {
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas: "hero" "side" "nav" "content";
    gap: 16px;
  }
  .profile-nav-rail {
    position: static;
  }
  .profile-side-rail { gap: 0; }
  .profile-side-rail .side-card + .side-card { padding-block: 3px; }
  .profile-hero { padding: 10px 6px 0; }
  .profile-hero__top { gap: 8px; }
  .profile-side-rail { grid-template-columns: minmax(0, 1fr); }
  .profile-side-rail:not(.expanded) .side-card { display: none; }
  .profile-summary {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 4px;
    padding: 10px;
    background: var(--color-brand-soft);
    color: var(--color-text-secondary);
    font-size: var(--font-size-sm);
    border: 0;
    border-radius: var(--radius-control);
  }
  .profile-summary span:last-child { display: inline-flex; align-items: center; gap: 4px; color: var(--color-brand); }
  .expanded .profile-summary svg { transform: rotate(180deg); }
  .profile-hero__actions { margin-top: 0; }
  .stat-rows { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
  .stat-row { display: grid; gap: 3px; }
  .side-card { padding: 12px; }
  .profile-nav-item__left { gap: 5px; }
  .profile-nav-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .profile-nav-rail .side-nav__item {
    width: auto;
    padding: 7px 6px;
    font-size: var(--font-size-sm);
  }
}
</style>
