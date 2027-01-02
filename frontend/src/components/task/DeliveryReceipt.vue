<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import { computed, ref } from 'vue'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDateTime, formatDeadlineMoment } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import TaskExcerpt from './TaskExcerpt.vue'
import CompletionSubmissions from './CompletionSubmissions.vue'

const props = defineProps<{ submissions: Schema<'CompletionSubmissionView'>[] }>()
const latest = computed(() => props.submissions[0]?.proof)
const comparing = ref(false)
</script>

<template>
  <section v-if="latest" class="receipt">
    <header>
      <h2>{{ submissions.length > 1 ? '补交说明' : '完成说明' }}</h2>
      <AskAgent :label="latest.description" :reference="{ type: 'proof', taskId: latest.taskId, proofId: latest.id }" />
      <span v-if="latest.deliveryDeadline && campusTimestamp(latest.submittedAt) > campusTimestamp(latest.deliveryDeadline)" class="late">逾期提交</span>
      <time v-if="latest.submittedAt" class="tabular" :datetime="latest.submittedAt" :data-tip="formatDateTime(latest.submittedAt)">
        {{ formatDeadlineMoment(latest.submittedAt) }} 提交
      </time>
    </header>
    <TaskExcerpt v-if="latest.description" :text="latest.description" label="完成说明" :lines="5" />
    <div v-if="submissions[0]?.attachments?.length" class="photos">
      <BusinessImage v-for="image in submissions[0].attachments" :key="image.id" :src="image.fileUrl" :alt="image.fileName || '提交的图片'" fit="contain" />
    </div>
    <section v-if="submissions[1]?.proof?.rejectReason" class="correction">
      <strong>上次退回原因</strong>
      <TaskExcerpt :text="submissions[1].proof.rejectReason" label="退回原因" :lines="2" />
    </section>
    <el-button v-if="submissions.length > 1" link type="primary" @click="comparing = true">对比上次提交</el-button>
    <el-dialog v-model="comparing" title="对比两次提交" append-to-body destroy-on-close width="min(94vw, 880px)">
      <div class="comparison">
        <CompletionSubmissions title="上次提交" :submissions="submissions.slice(1, 2)" />
        <CompletionSubmissions title="本次提交" :submissions="submissions.slice(0, 1)" />
      </div>
      <CompletionSubmissions v-if="submissions.length > 2" title="更早的提交" :submissions="submissions.slice(2)" />
    </el-dialog>
  </section>
</template>

<style scoped>
.receipt { display: grid; gap: 12px; }
header { display: flex; gap: 6px 12px; align-items: center; flex-wrap: wrap; }
time { margin-left: auto; color: var(--color-text-muted); font-size: .8125rem; }
h2 { margin: 0; font-size: var(--font-size-base); }
.correction { border-left: 3px solid var(--color-border); padding-left: 12px; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.late { color: var(--color-warning-text); font-size: var(--font-size-sm); }
.el-button { justify-self: start; }
.comparison { display: grid; gap: 12px; grid-template-columns: repeat(2, minmax(0, 1fr)); }
.photos { display: flex; flex-wrap: wrap; gap: 8px; }
.photos .el-image { width: min(116px, 46%); aspect-ratio: 3/2; border-radius: 7px; background: var(--color-surface-subtle); border: 1px solid var(--color-border); }
.comparison :deep(.business-thumbnail) { width: min(100%, 150px); height: 112px; }
@media (max-width: 640px) {
  .comparison { grid-template-columns: 1fr; }
}
</style>
