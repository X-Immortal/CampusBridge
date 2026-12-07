<script setup lang="ts">
import type { Schema } from '@/api/types'
import { creditLevels } from '@/constants/account'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

defineProps<{ userId?: number; name?: string; reputation?: Schema<'PublicReputation'> }>()
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })
</script>

<template>
  <div v-if="userId" class="stack">
    <div class="actions">
      <router-link :to="{ name: 'user-profile', params: { userId } }">{{ name || `用户 ${userId}` }}</router-link>
      <el-tag v-if="reputation?.verified" type="success" effect="plain">已实名</el-tag>
      <DisplayLabel :value="reputation?.creditLevel" :labels="creditLevels" />
      <span v-if="reputation?.creditScore !== undefined">信用 {{ reputation.creditScore }} 分</span>
    </div>
    <template v-if="reputation?.reviewSummary">
      <small class="muted">
        平均 {{ (reputation.reviewSummary.averageRating ?? 0).toFixed(1) }} 星 ·
        发布完成 {{ reputation.reviewSummary.requesterCompletedCount ?? 0 }} 次（好评 {{ percent.format(reputation.reviewSummary.requesterPositiveRate ?? 0) }}） ·
        接单完成 {{ reputation.reviewSummary.providerCompletedCount ?? 0 }} 次（好评 {{ percent.format(reputation.reviewSummary.providerPositiveRate ?? 0) }}）
      </small>
    </template>
  </div>
</template>
