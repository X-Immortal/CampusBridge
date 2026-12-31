<script setup lang="ts">
import { computed, watch } from 'vue'
import { ArrowUpRight } from '@lucide/vue'
import { getDispute } from '@/api/task'
import type { Schema } from '@/api/types'
import { disputeRulings } from '@/constants/governance'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import TaskExcerpt from './TaskExcerpt.vue'

const props = defineProps<{
  dispute: Schema<'TaskDisputeView'>
  author: (user?: number | null) => string
  evidence?: Schema<'TaskHistoryView'>
}>()

const { data, load } = useRequest<Schema<'Evidence'>[]>()
const recentImages = computed(() => data.value?.slice(0, 2))
watch(() => props.dispute, dispute => {
  const id = dispute.id
  if (id && dispute.status === 'OPEN') {
    void load(async () => [...((await getDispute(id)).images ?? [])]
      .sort((a, b) => (b.createdAt ?? '').localeCompare(a.createdAt ?? '')))
  }
}, { immediate: true })
</script>

<template>
  <section class="case">
    <template v-if="dispute.ruling">
      <h2>{{ disputeRulings[dispute.ruling] }}</h2>
      <TaskExcerpt v-if="dispute.rulingNote" :text="dispute.rulingNote" label="处理说明" />
      <p class="muted">{{ formatDateTime(dispute.handledAt) }} 平台已处理</p>
    </template>
    <template v-else>
      <h2>{{ author(dispute.initiatorId) }}申请了平台介入</h2>
      <TaskExcerpt v-if="dispute.reason" :text="dispute.reason" label="问题描述" />
      <template v-if="evidence">
        <h3>{{ author(evidence.operatorId) }}补充了材料 · {{ formatDateTime(evidence.createdAt) }}</h3>
        <TaskExcerpt v-if="evidence.note" :text="evidence.note" label="材料说明" :lines="3" />
      </template>
      <div v-if="recentImages?.length" class="actions" aria-label="最近上传的图片">
        <figure v-for="image in recentImages" :key="image.file?.id">
          <BusinessImage :src="image.file?.fileUrl" :alt="image.file?.fileName" fit="contain" />
          <figcaption class="muted">{{ author(image.uploaderId) }}上传</figcaption>
        </figure>
      </div>
    </template>
    <router-link class="action-link" :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">{{ dispute.ruling ? '查看处理结果' : '查看处理进度' }} <ArrowUpRight :size="14" /></router-link>
  </section>
</template>

<style scoped>
.case { display: grid; gap: 10px; }
h2, h3, p { margin: 0; }
h2 { font-size: 16px; }
h3 { margin-top: 8px; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
figure { margin: 0; width: min(45%, 150px); }
figcaption { margin-top: 4px; font-size: var(--font-size-xs); }
.el-image { width: 100%; aspect-ratio: 4/3; border-radius: 8px; background: var(--color-surface-subtle); }
.action-link { justify-self: start; }
</style>
