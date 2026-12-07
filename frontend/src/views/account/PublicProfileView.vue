<script setup lang="ts">
import { watch } from 'vue'
import { getUserHomepage } from '@/api/account'
import type { Result } from '@/api/types'
import { creditLevels } from '@/constants/account'
import { formatPercent } from '@/composables/presentation'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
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
    <div v-if="profile" class="stack">
      <el-card>
        <div class="actions">
          <BusinessImage v-if="profile.avatarUrl" :src="profile.avatarUrl" alt="头像" class="person-avatar" />
          <h1>{{ profile.nickname }}</h1>
          <el-tag v-if="profile.verified" type="success">已实名</el-tag>
          <DisplayLabel :value="profile.creditLevel" :labels="creditLevels" />
          <span v-if="profile.creditScore !== undefined">信用分 {{ profile.creditScore }}</span>
          <ChatStartButton :peer-id="profile.userId" />
          <ReportButton v-if="profile.userId !== session.identity?.id" target-type="USER" :target-id="profile.userId" />
        </div>
        <p v-if="profile.campus || profile.college" class="muted">{{ [profile.campus, profile.college].filter(Boolean).join(' · ') }}</p>
        <p v-if="profile.bio" class="preserve-lines">{{ profile.bio }}</p>
        <div v-if="profile.interestTags?.length || profile.skillTags?.length" class="actions">
          <el-tag v-for="tag in profile.interestTags" :key="tag" effect="plain">{{ tag }}</el-tag>
          <el-tag v-for="tag in profile.skillTags" :key="tag" type="info" effect="plain">{{ tag }}</el-tag>
        </div>
      </el-card>
      <el-card v-if="profile.reviewSummary">
        <h2 class="section-title">履约评价</h2>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="发单完成">{{ profile.reviewSummary.requesterCompletedCount ?? 0 }} 次</el-descriptions-item>
          <el-descriptions-item label="发单好评率">{{ formatPercent(profile.reviewSummary.requesterPositiveRate) }}</el-descriptions-item>
          <el-descriptions-item label="接单完成">{{ profile.reviewSummary.providerCompletedCount ?? 0 }} 次</el-descriptions-item>
          <el-descriptions-item label="接单好评率">{{ formatPercent(profile.reviewSummary.providerPositiveRate) }}</el-descriptions-item>
        </el-descriptions>
      </el-card>
      <el-card :key="userId">
        <el-tabs>
          <el-tab-pane label="收到的评价"><PublicReviewList :user-id="userId" /></el-tab-pane>
          <el-tab-pane label="公开发单" lazy><PublicTaskList :user-id="userId" /></el-tab-pane>
        </el-tabs>
      </el-card>
    </div>
  </LoadState>
</template>
