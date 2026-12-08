<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { BadgeCheck, MapPin, Shield, ShieldBan, Star } from '@lucide/vue'
import { getUserHomepage } from '@/api/account'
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
import PublicReviewList from '@/components/account/PublicReviewList.vue'
import PublicTaskList from '@/components/account/PublicTaskList.vue'

const session = useSessionStore()
const props = defineProps<{ userId: number }>()
const { data: profile, loading, error, load } = useRequest<Result<'getUserHomepage'>>()
const { busy, run } = useAction()
const activeTab = ref<'reviews' | 'tasks'>('reviews')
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

async function toggleBlock() {
  if (!session.identity || isSelf.value) return
  if (!blocked.value) {
    const confirmed = await ElMessageBox.confirm('拉黑后，双方将无法互相发送新私聊消息。', '拉黑该用户', {
      confirmButtonText: '确认拉黑', cancelButtonText: '取消', type: 'warning'
    }).then(() => true, () => false)
    if (!confirmed) return
  }
  await run(async () => {
    if (blocked.value) {
      await unblockUser(props.userId)
      blocked.value = false
    } else {
      const result = await blockUser(props.userId)
      blocked.value = Boolean(result.blocked)
    }
  }, blocked.value ? '已解除拉黑' : '已拉黑该用户')
}

watch([() => props.userId, () => session.identity?.id], () => {
  activeTab.value = 'reviews'
  void reload()
}, { immediate: true })
</script>

<template>
  <section class="page-narrow stack">
    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="profile" class="stack stack--lg">
        <article class="paper-surface profile-hero">
          <div class="profile-hero__top">
            <div class="profile-hero__identity">
              <UserAvatar :src="profile.avatarUrl" :name="profile.nickname" size="lg" preview />
              <div class="profile-hero__copy">
                <div class="actions">
                  <h1 class="profile-hero__name">{{ profile.nickname || '校园用户' }}</h1>
                  <span v-if="profile.verified" class="cb-badge cb-badge--success">
                    <BadgeCheck :size="13" aria-hidden="true" />
                    已校园实名
                  </span>
                  <DisplayLabel :value="profile.creditLevel" :labels="creditLevels" :dot="false" />
                </div>

                <div class="profile-hero__meta">
                  <span v-if="profile.campus || profile.college" class="meta-item">
                    <MapPin :size="13" aria-hidden="true" />
                    {{ [profile.campus, profile.college].filter(Boolean).join(' · ') }}
                  </span>
                  <span v-if="profile.creditScore !== undefined" class="meta-item tabular">
                    <Shield :size="13" aria-hidden="true" />
                    平台信用分 <strong>{{ profile.creditScore }}</strong> / 100
                  </span>
                </div>
              </div>
            </div>

            <div class="actions">
              <template v-if="isSelf">
                <router-link class="quiet-control" :to="{ name: 'account' }">编辑个人资料</router-link>
              </template>
              <template v-else>
                <ChatStartButton :peer-id="profile.userId" />
                <button
                  v-if="session.identity"
                  type="button"
                  class="quiet-control"
                  :disabled="busy"
                  @click="toggleBlock"
                >
                  <ShieldBan :size="14" aria-hidden="true" />
                  {{ blocked ? '解除拉黑' : '拉黑' }}
                </button>
                <ReportButton target-type="USER" :target-id="profile.userId" />
              </template>
            </div>
          </div>

          <p v-if="profile.bio" class="preserve-lines prose-text profile-hero__bio">{{ profile.bio }}</p>

          <div v-if="profile.interestTags?.length || profile.skillTags?.length" class="profile-tags">
            <span v-for="tag in profile.interestTags" :key="`i-${tag}`" class="cb-badge cb-badge--brand">{{ tag }}</span>
            <span v-for="tag in profile.skillTags" :key="`s-${tag}`" class="cb-badge cb-badge--neutral">{{ tag }}</span>
          </div>
        </article>

        <div v-if="profile.reviewSummary" class="reputation-grid tabular">
          <div class="paper-surface rep-tile">
            <span class="rep-tile__label">综合评分</span>
            <strong class="rep-tile__val rep-tile__val--gold">
              <Star :size="18" aria-hidden="true" />
              {{ (profile.reviewSummary.averageRating ?? 0).toFixed(1) }}
            </strong>
          </div>
          <div class="paper-surface rep-tile">
            <span class="rep-tile__label">发单完成</span>
            <strong class="rep-tile__val">{{ profile.reviewSummary.requesterCompletedCount ?? 0 }} 次</strong>
            <span class="rep-tile__sub">好评率 {{ formatPercent(profile.reviewSummary.requesterPositiveRate) }}</span>
          </div>
          <div class="paper-surface rep-tile">
            <span class="rep-tile__label">接单完成</span>
            <strong class="rep-tile__val">{{ profile.reviewSummary.providerCompletedCount ?? 0 }} 次</strong>
            <span class="rep-tile__sub">好评率 {{ formatPercent(profile.reviewSummary.providerPositiveRate) }}</span>
          </div>
        </div>

        <section :key="userId" class="paper-list">
          <header class="paper-list__head">
            <div class="tab-strip" role="tablist" aria-label="公开记录">
              <button
                type="button"
                role="tab"
                class="tab-strip__btn"
                :class="{ 'is-active': activeTab === 'reviews' }"
                :aria-selected="activeTab === 'reviews'"
                @click="activeTab = 'reviews'"
              >
                收到的评价
              </button>
              <button
                type="button"
                role="tab"
                class="tab-strip__btn"
                :class="{ 'is-active': activeTab === 'tasks' }"
                :aria-selected="activeTab === 'tasks'"
                @click="activeTab = 'tasks'"
              >
                公开发单记录
              </button>
            </div>
          </header>
          <div class="profile-tab-body">
            <PublicReviewList v-if="activeTab === 'reviews'" :user-id="userId" />
            <PublicTaskList v-else :user-id="userId" />
          </div>
        </section>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.profile-hero {
  padding: 22px clamp(18px, 3vw, 28px);
}

.profile-hero__top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.profile-hero__identity {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.profile-hero__copy {
  display: grid;
  gap: 8px;
}

.profile-hero__name {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.2;
}

.profile-hero__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 16px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.profile-hero__bio {
  margin: 16px 0 0;
  padding-top: 14px;
  border-top: 1px solid var(--color-border-soft);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.profile-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 14px;
}

.reputation-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
  gap: 14px;
}

.rep-tile {
  display: grid;
  gap: 4px;
  padding: 16px 20px;
}

.rep-tile__label {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.rep-tile__val {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 1.45rem;
  color: var(--color-text);
}

.rep-tile__val--gold {
  color: var(--color-gold);
}

.rep-tile__sub {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.profile-tab-body {
  padding: 16px 20px 20px;
}
</style>
