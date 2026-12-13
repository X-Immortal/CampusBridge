<script setup lang="ts">
import { computed, ref } from 'vue'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import TaskExcerpt from './TaskExcerpt.vue'
import CompletionSubmissions from './CompletionSubmissions.vue'

const props = defineProps<{ submissions: Schema<'CompletionSubmissionView'>[]; compact: boolean; completed?: boolean; expanded: boolean }>()
const latest = computed(() => props.submissions[0]?.proof)
const comparing = ref(false)
const showingHistory = ref(props.expanded)
</script>

<template>
  <details v-if="compact" :open="expanded" @toggle="showingHistory = ($event.target as HTMLDetailsElement).open">
    <summary>交付记录 · {{ submissions.length }} 次提交</summary>
    <CompletionSubmissions v-if="showingHistory" :submissions="submissions" />
  </details>
  <section v-else-if="latest" class="receipt">
    <header>
      <h2>{{ submissions.length > 1 ? '补交说明' : '交付说明' }}</h2>
      <time class="muted">{{ formatDateTime(latest.submittedAt) }} 提交</time>
      <span v-if="latest.deliveryDeadline && campusTimestamp(latest.submittedAt) > campusTimestamp(latest.deliveryDeadline)" class="late">逾期提交</span>
    </header>
    <TaskExcerpt v-if="latest.description" :text="latest.description" label="交付说明" :lines="completed ? 3 : 5" />
    <div v-if="submissions[0]?.attachments?.length" class="photos" :class="{ small: completed || submissions[0].attachments.length > 2 }">
      <BusinessImage v-for="image in submissions[0].attachments" :key="image.id" :src="image.fileUrl" :alt="image.fileName || '交付图片'" fit="contain" />
    </div>
    <section v-if="!completed && submissions[1]?.proof?.rejectReason" class="correction">
      <strong>上次退回原因</strong>
      <TaskExcerpt :text="submissions[1].proof.rejectReason" label="退回原因" :lines="2" />
    </section>
    <el-button v-if="submissions.length > 1" link type="primary" @click="comparing = true">对照上次提交</el-button>
    <el-dialog v-model="comparing" title="对照交付记录" append-to-body destroy-on-close width="min(94vw, 880px)">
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
h2 { margin: 0; font-size: 16px; }
.correction { border-left: 3px solid var(--color-border); padding-left: 12px; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.late { color: var(--color-warning-text); font-size: var(--font-size-sm); }
.el-button { justify-self: start; }
.photos, .comparison { display: grid; gap: 12px; grid-template-columns: repeat(2, minmax(0, 1fr)); }
.photos .el-image { width: 100%; aspect-ratio: 4/3; border-radius: 10px; background: var(--color-surface-subtle); }
.photos .el-image:only-child { grid-column: 1/-1; max-height: 300px; }
.photos.small { grid-template-columns: repeat(auto-fill, minmax(min(30%, 110px), 1fr)); }
.photos.small .el-image:only-child { grid-column: 1; }
.comparison :deep(.business-thumbnail) { width: min(100%, 150px); height: 112px; }
summary { cursor: pointer; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
details :deep(.task-subsection) { padding: 14px 0 0; border: 0; }
@media (max-width: 640px) {
  .comparison { grid-template-columns: 1fr; }
}
</style>
