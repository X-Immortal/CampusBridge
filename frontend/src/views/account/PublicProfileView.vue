<script setup lang="ts">
import { watch } from 'vue'
import { BadgeCheck, MapPin, Shield, Star } from '@lucide/vue'
import { getUserHomepage } from '@/api/account'
import type { Result } from '@/api/types'
import { creditLevels } from '@/constants/account'
import { formatPercent } from '@/composables/presentation'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PublicReviewList from '@/components/account/PublicReviewList.vue'
import PublicTaskList from '@/components/account/PublicTaskList.vue'

const session = useSessionStore()
const props = defineProps<{ userId: number }>()
const { data: profile, loading, error, load } = useRequest<Result<'getUserHomepage'>>()
const reload = () => load(() => getUserHomepage(props.userId))
watch(() => props.userId, reload, { immediate: true })
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div v-if="profile" class="stack stack--lg">
      <el-card class="profile-hero">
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
            <router-link v-if="profile.userId === session.identity?.id" :to="{ name: 'account' }">
              <el-button>编辑个人资料</el-button>
            </router-link>
            <ChatStartButton :peer-id="profile.userId" />
            <ReportButton v-if="profile.userId !== session.identity?.id" target-type="USER" :target-id="profile.userId" />
          </div>
        </div>

        <p v-if="profile.bio" class="preserve-lines prose-text profile-hero__bio">{{ profile.bio }}</p>

        <div v-if="profile.interestTags?.length || profile.skillTags?.length" class="profile-tags">
          <span v-for="tag in profile.interestTags" :key="`i-${tag}`" class="cb-badge cb-badge--brand">{{ tag }}</span>
          <span v-for="tag in profile.skillTags" :key="`s-${tag}`" class="cb-badge cb-badge--neutral">{{ tag }}</span>
        </div>
      </el-card>

      <div v-if="profile.reviewSummary" class="reputation-grid tabular">
        <div class="rep-tile">
          <span class="rep-tile__label">综合评分</span>
          <strong class="rep-tile__val rep-tile__val--gold">
            <Star :size="18" aria-hidden="true" />
            {{ (profile.reviewSummary.averageRating ?? 0).toFixed(1) }}
          </strong>
        </div>
        <div class="rep-tile">
          <span class="rep-tile__label">发单完成</span>
          <strong class="rep-tile__val">{{ profile.reviewSummary.requesterCompletedCount ?? 0 }} 次</strong>
          <span class="rep-tile__sub">好评率 {{ formatPercent(profile.reviewSummary.requesterPositiveRate) }}</span>
        </div>
        <div class="rep-tile">
          <span class="rep-tile__label">接单完成</span>
          <strong class="rep-tile__val">{{ profile.reviewSummary.providerCompletedCount ?? 0 }} 次</strong>
          <span class="rep-tile__sub">好评率 {{ formatPercent(profile.reviewSummary.providerPositiveRate) }}</span>
        </div>
      </div>

      <el-card :key="userId">
        <el-tabs>
          <el-tab-pane label="收到的评价"><PublicReviewList :user-id="userId" /></el-tab-pane>
          <el-tab-pane label="公开发单记录" lazy><PublicTaskList :user-id="userId" /></el-tab-pane>
        </el-tabs>
      </el-card>
    </div>
  </LoadState>
</template>

<style scoped>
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
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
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
</style>
