<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowLeftRight, BadgeCheck, MapPin, Shield, ShieldBan, Star, UserCheck, UserPlus } from '@lucide/vue'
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

watch([() => props.userId, () => session.identity?.id], () => {
  activeTab.value = 'posts'
  void reload()
}, { immediate: true })
</script>

<template>
  <section class="page-detail">
    <LoadState :loading="loading && !profile" :error="error" @retry="reload">
      <div v-if="profile" class="profile-layout">
        <aside class="browse-rail profile-rail" aria-label="用户主页档案">
          <article class="paper-surface profile-card">
            <div class="profile-card__head">
              <UserAvatar :src="profile.avatarUrl" :name="profile.nickname" size="lg" preview />
              <div class="profile-card__identity">
                <h1 class="profile-card__name">{{ profile.nickname || '校园用户' }}</h1>
                <div class="profile-card__badges">
                  <span v-if="profile.verified" class="cb-badge cb-badge--success">
                    <BadgeCheck :size="12" aria-hidden="true" />
                    已实名
                  </span>
                  <DisplayLabel :value="profile.creditLevel" :labels="creditLevels" :dot="false" />
                </div>
              </div>
            </div>

            <div class="profile-card__meta">
              <span v-if="profile.campus || profile.college" class="meta-item">
                <MapPin :size="13" aria-hidden="true" />
                {{ [profile.campus, profile.college].filter(Boolean).join(' · ') }}
              </span>
              <span v-if="profile.creditScore !== undefined" class="meta-item tabular">
                <Shield :size="13" aria-hidden="true" />
                信用分 <strong>{{ profile.creditScore }}</strong> / 100
              </span>
            </div>

            <p v-if="profile.bio" class="preserve-lines profile-card__bio">{{ profile.bio }}</p>

            <div v-if="profile.interestTags?.length || profile.skillTags?.length" class="profile-tags">
              <span v-for="tag in profile.interestTags" :key="`i-${tag}`" class="cb-badge cb-badge--brand">{{ tag }}</span>
              <span v-for="tag in profile.skillTags" :key="`s-${tag}`" class="cb-badge cb-badge--neutral">{{ tag }}</span>
            </div>

            <div class="follow-stats tabular">
              <button
                type="button"
                class="follow-stat"
                :class="{ 'is-active': activeTab === 'following' }"
                @click="activeTab = 'following'"
              >
                <strong>{{ profile.followingCount ?? 0 }}</strong>
                <span>关注</span>
              </button>
              <button
                type="button"
                class="follow-stat"
                :class="{ 'is-active': activeTab === 'followers' }"
                @click="activeTab = 'followers'"
              >
                <strong>{{ profile.followerCount ?? 0 }}</strong>
                <span>粉丝</span>
              </button>
            </div>

            <div class="profile-card__actions">
              <template v-if="isSelf">
                <router-link class="paper-action paper-action--primary profile-action-full" :to="{ name: 'account' }">
                  编辑个人资料
                </router-link>
              </template>
              <template v-else>
                <div class="profile-primary-row">
                  <button
                    type="button"
                    class="paper-action"
                    :class="profile.followedByCurrentUser ? '' : 'paper-action--primary'"
                    :disabled="busy"
                    @click="toggleFollow"
                  >
                    <ArrowLeftRight v-if="profile.mutualFollow" :size="14" aria-hidden="true" />
                    <UserCheck v-else-if="profile.followedByCurrentUser" :size="14" aria-hidden="true" />
                    <UserPlus v-else :size="14" aria-hidden="true" />
                    {{ profile.mutualFollow ? '互相关注' : profile.followedByCurrentUser ? '已关注' : '关注' }}
                  </button>
                  <ChatStartButton :peer-id="profile.userId" size="default" />
                </div>
                <div class="profile-secondary-row">
                  <button
                    v-if="session.identity"
                    type="button"
                    class="quiet-control profile-sub-btn"
                    :disabled="busy"
                    @click="toggleBlock"
                  >
                    <ShieldBan :size="13" aria-hidden="true" />
                    {{ blocked ? '解除拉黑' : '拉黑' }}
                  </button>
                  <ReportButton target-type="USER" :target-id="profile.userId" />
                </div>
              </template>
            </div>
          </article>

          <section v-if="profile.reviewSummary" class="paper-surface rep-card tabular" aria-label="履约信誉画像">
            <div class="rep-card__head">
              <h2>履约信誉</h2>
              <span class="rep-score">
                <Star :size="15" aria-hidden="true" />
                <strong>{{ (profile.reviewSummary.averageRating ?? 0).toFixed(1) }}</strong>
              </span>
            </div>
            <div class="rep-card__grid">
              <div class="rep-metric">
                <span class="rep-metric__label">发单完成</span>
                <strong>{{ profile.reviewSummary.requesterCompletedCount ?? 0 }} 次</strong>
                <span class="rep-metric__sub">好评 {{ formatPercent(profile.reviewSummary.requesterPositiveRate) }}</span>
              </div>
              <div class="rep-metric">
                <span class="rep-metric__label">接单完成</span>
                <strong>{{ profile.reviewSummary.providerCompletedCount ?? 0 }} 次</strong>
                <span class="rep-metric__sub">好评 {{ formatPercent(profile.reviewSummary.providerPositiveRate) }}</span>
              </div>
            </div>
          </section>
        </aside>

        <div :key="userId" class="browse-main stack">
          <div class="profile-tabs" role="tablist" aria-label="用户主页内容切换">
            <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': activeTab === 'posts' }" :aria-selected="activeTab === 'posts'" @click="activeTab = 'posts'">
              公开发帖
            </button>
            <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': activeTab === 'tasks' }" :aria-selected="activeTab === 'tasks'" @click="activeTab = 'tasks'">
              公开发单
            </button>
            <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': activeTab === 'reviews' }" :aria-selected="activeTab === 'reviews'" @click="activeTab = 'reviews'">
              收到的评价
            </button>
            <button type="button" role="tab" class="tab-strip__btn tabular" :class="{ 'is-active': activeTab === 'following' }" :aria-selected="activeTab === 'following'" @click="activeTab = 'following'">
              关注 {{ profile.followingCount ?? 0 }}
            </button>
            <button type="button" role="tab" class="tab-strip__btn tabular" :class="{ 'is-active': activeTab === 'followers' }" :aria-selected="activeTab === 'followers'" @click="activeTab = 'followers'">
              粉丝 {{ profile.followerCount ?? 0 }}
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
.profile-card {
  display: grid;
  gap: 14px;
  padding: 20px;
}

.profile-card__head {
  display: flex;
  align-items: center;
  gap: 14px;
}

.profile-card__identity {
  display: grid;
  gap: 6px;
  min-width: 0;
}

.profile-card__name {
  margin: 0;
  font-size: var(--font-size-xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.25;
  overflow-wrap: anywhere;
}

.profile-card__badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.profile-card__meta {
  display: grid;
  gap: 6px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.profile-card__bio {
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

.follow-stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.follow-stat {
  display: grid;
  justify-items: center;
  gap: 2px;
  padding: 9px 8px;
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  transition: border-color var(--transition-fast), background-color var(--transition-fast);
}

.follow-stat:hover,
.follow-stat.is-active {
  border-color: var(--color-brand-border);
  background: var(--color-brand-soft);
}

.follow-stat strong {
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--color-text);
}

.follow-stat span {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.profile-card__actions {
  display: grid;
  gap: 8px;
}

.profile-action-full {
  width: 100%;
}

.profile-primary-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.profile-primary-row > * {
  width: 100%;
}

.profile-secondary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.profile-sub-btn {
  min-height: 28px;
  padding: 3px 10px;
  font-size: var(--font-size-xs);
}

.rep-card {
  display: grid;
  gap: 12px;
  padding: 16px 20px;
}

.rep-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.rep-card__head h2 {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--color-text);
}

.rep-score {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--color-gold);
  font-size: var(--font-size-lg);
}

.rep-card__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.rep-metric {
  display: grid;
  gap: 2px;
  padding: 10px 12px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
}

.rep-metric__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.rep-metric strong {
  font-size: var(--font-size-lg);
  color: var(--color-text);
}

.rep-metric__sub {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.profile-tabs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border-radius: var(--radius-card);
  background: var(--color-surface);
  border: var(--rail-border);
}

.review-panel {
  padding: 16px 20px;
}
</style>
