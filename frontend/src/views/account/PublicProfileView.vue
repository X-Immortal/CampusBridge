<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  ArrowLeftRight, BadgeCheck, Flag, MapPin, MoreHorizontal, Shield, ShieldBan, Star, UserCheck, UserPlus
} from '@lucide/vue'
import { followUser, getUserHomepage, unfollowUser } from '@/api/account'
import { blockUser, checkBlock, unblockUser } from '@/api/chat'
import type { Result } from '@/api/types'
import { creditLevels } from '@/constants/account'
import { formatPercent } from '@/composables/presentation'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PublicPostList from '@/components/account/PublicPostList.vue'
import PublicReviewList from '@/components/account/PublicReviewList.vue'
import PublicTaskList from '@/components/account/PublicTaskList.vue'
import FollowListPanel from '@/components/account/FollowListPanel.vue'

type ProfileTab = 'posts' | 'tasks' | 'reviews' | 'following' | 'followers'

const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const props = defineProps<{ userId: number }>()
const { data: profile, loading, error, load } = useRequest<Result<'getUserHomepage'>>()
const { busy, run } = useAction()
const activeTab = ref<ProfileTab>('posts')
const blocked = ref(false)
const reportRef = ref<InstanceType<typeof ReportButton>>()
const isSelf = computed(() => !!session.identity && session.identity.id === props.userId)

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
    const confirmed = await ElMessageBox.confirm('拉黑后，双方将自动解除关注且无法互相发送新私聊消息。', '拉黑该用户', {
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
  activeTab.value = 'posts'
  void reload()
}, { immediate: true })
</script>

<template>
  <section class="page-narrow stack">
    <LoadState :loading="loading && !profile" :error="error" @retry="reload">
      <div v-if="profile" class="stack">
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

                <div class="profile-hero__meta">
                  <span v-if="profile.campus || profile.college" class="meta-item">
                    <MapPin :size="13" aria-hidden="true" />
                    {{ [profile.campus, profile.college].filter(Boolean).join(' · ') }}
                  </span>
                  <span v-if="profile.creditScore !== undefined" class="meta-item tabular">
                    <Shield :size="13" aria-hidden="true" />
                    信用分 <strong>{{ profile.creditScore }}</strong> / 100
                  </span>
                </div>

                <p v-if="profile.bio" class="preserve-lines profile-hero__bio">{{ profile.bio }}</p>

                <div v-if="profile.interestTags?.length || profile.skillTags?.length" class="profile-tags">
                  <span v-for="tag in profile.interestTags" :key="`i-${tag}`" class="cb-badge cb-badge--brand">{{ tag }}</span>
                  <span v-for="tag in profile.skillTags" :key="`s-${tag}`" class="cb-badge cb-badge--neutral">{{ tag }}</span>
                </div>
              </div>
            </div>

            <div class="profile-hero__actions">
              <template v-if="isSelf">
                <router-link :to="{ name: 'account' }">
                  <el-button type="primary">编辑个人资料</el-button>
                </router-link>
              </template>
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

          <div v-if="profile.reviewSummary" class="profile-hero__metrics tabular" aria-label="履约信誉画像">
            <div class="hero-metric">
              <span class="hero-metric__label">综合评分</span>
              <span class="hero-metric__score">
                <Star :size="14" aria-hidden="true" />
                <strong>{{ (profile.reviewSummary.averageRating ?? 0).toFixed(1) }}</strong>
              </span>
            </div>
            <div class="hero-metric">
              <span class="hero-metric__label">发单完成</span>
              <strong>{{ profile.reviewSummary.requesterCompletedCount ?? 0 }} 次</strong>
              <span class="muted">好评 {{ formatPercent(profile.reviewSummary.requesterPositiveRate) }}</span>
            </div>
            <div class="hero-metric">
              <span class="hero-metric__label">接单完成</span>
              <strong>{{ profile.reviewSummary.providerCompletedCount ?? 0 }} 次</strong>
              <span class="muted">好评 {{ formatPercent(profile.reviewSummary.providerPositiveRate) }}</span>
            </div>
          </div>
        </header>

        <div :key="userId" class="stack">
          <div class="profile-tabs" role="tablist" aria-label="用户主页内容切换">
            <button type="button" role="tab" class="profile-tab" :class="{ 'is-active': activeTab === 'posts' }" :aria-selected="activeTab === 'posts'" @click="activeTab = 'posts'">
              公开发帖
            </button>
            <button type="button" role="tab" class="profile-tab" :class="{ 'is-active': activeTab === 'tasks' }" :aria-selected="activeTab === 'tasks'" @click="activeTab = 'tasks'">
              公开发单
            </button>
            <button type="button" role="tab" class="profile-tab" :class="{ 'is-active': activeTab === 'reviews' }" :aria-selected="activeTab === 'reviews'" @click="activeTab = 'reviews'">
              收到的评价
            </button>
            <button type="button" role="tab" class="profile-tab tabular" :class="{ 'is-active': activeTab === 'following' }" :aria-selected="activeTab === 'following'" @click="activeTab = 'following'">
              关注 <span class="profile-tab__num">{{ profile.followingCount ?? 0 }}</span>
            </button>
            <button type="button" role="tab" class="profile-tab tabular" :class="{ 'is-active': activeTab === 'followers' }" :aria-selected="activeTab === 'followers'" @click="activeTab = 'followers'">
              粉丝 <span class="profile-tab__num">{{ profile.followerCount ?? 0 }}</span>
            </button>
          </div>

          <PublicPostList v-if="activeTab === 'posts'" :user-id="userId" />
          <PublicTaskList v-else-if="activeTab === 'tasks'" :user-id="userId" />
          <section v-else-if="activeTab === 'reviews'" class="paper-surface review-panel">
            <PublicReviewList :user-id="userId" />
          </section>
          <FollowListPanel v-else :user-id="userId" :kind="activeTab" />
        </div>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.profile-hero {
  display: grid;
  gap: 16px;
  padding: 22px 24px 18px;
}

.profile-hero__top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px 24px;
}

.profile-hero__identity {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  min-width: 0;
  flex: 1 1 360px;
}

.profile-hero__info {
  display: grid;
  gap: 8px;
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
  font-size: var(--font-size-2xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.2;
  overflow-wrap: anywhere;
}

.profile-hero__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 18px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.profile-hero__bio {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
}

.profile-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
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

.profile-hero__metrics {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 28px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border-soft);
  font-size: var(--font-size-sm);
}

.hero-metric {
  display: inline-flex;
  align-items: baseline;
  gap: 7px;
}

.hero-metric__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.hero-metric__score {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--color-gold);
}

.profile-tabs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  border-bottom: 1px solid var(--color-border);
}

.profile-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 10px 14px;
  border: 0;
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: color var(--transition-fast);
}

.profile-tab:hover {
  color: var(--color-text);
}

.profile-tab.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

.profile-tab.is-active::after {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -1px;
  height: 2px;
  background: var(--color-brand);
}

.profile-tab__num {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.profile-tab.is-active .profile-tab__num {
  color: var(--color-brand);
}

.review-panel {
  padding: 16px 20px;
}
</style>
