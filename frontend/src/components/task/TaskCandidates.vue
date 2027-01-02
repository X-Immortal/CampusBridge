<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import { announceChange } from '@/composables/tabChanges'
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError } from '@/api/http'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { acceptApplication } from '@/api/task'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction } from '@/composables/useRequest'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import TaskOptions from './TaskOptions.vue'
import TaskByline from './TaskByline.vue'

const props = defineProps<{ taskId: number; termsVersion?: number; recruiting: boolean; items: Schema<'TaskCandidateView'>[] }>()
const emit = defineEmits<{ selected: []; refresh: [] }>()
const route = useRoute()
const focusId = computed(() => Number(route.query.application))
const { busy, run } = useAction()

const waiting = computed(() => [...props.items].sort((a, b) =>
  Number(b.applicationId === focusId.value) - Number(a.applicationId === focusId.value)))

async function select(candidate: Schema<'TaskCandidateView'>) {
  const { taskId, termsVersion } = props
  const id = candidate.applicationId
  if (!id || !termsVersion || !props.recruiting) return
  try {
    await ElMessageBox.confirm(`选定 ${candidate.nickname || '该申请人'} 后任务立即开始，其他申请将结束。之后取消任务需要双方同意。`, '确认接单人', {
      type: 'info', confirmButtonText: '选定并开始任务', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(async () => {
    try {
      await acceptApplication(taskId, id, { termsVersion })
      announceChange({ kind: 'task', taskId, action: 'updated' })
    } catch (error) {
      if (error instanceof ApiError && (error.status === 409 || error.status === 403)) {
        emit('refresh')
        if (error.status === 409) throw new Error('任务或申请人已更新，请重新核对。')
      }
      throw error
    }
  }, '已选定接单人')) emit('selected')
}
</script>

<template>
  <section class="candidates">
    <h2 v-if="items.length">接单申请 <span>{{ items.length }}</span></h2>
    <p v-else class="muted">暂无接单申请</p>
    <p v-if="items.length && focusId && !items.some(item => item.applicationId === focusId)" class="muted">目前无法选择这位申请人。</p>
    <article v-for="candidate in waiting" :key="candidate.applicationId" class="candidate" :class="{ focused: candidate.applicationId === focusId }">
      <TaskByline role="APPLICANT" :user-id="candidate.applicantId" :name="candidate.nickname" :avatar-url="candidate.avatarUrl" :reputation="candidate"
        :note="formatRelativeTime(candidate.createdAt) + ' 申请'" />
      <p class="preserve-lines" :data-tip="formatDateTime(candidate.createdAt)">{{ candidate.message }}</p>
      <div class="actions">
        <ChatStartButton :peer-id="candidate.applicantId" :context="{ type: 'TASK', id: taskId }" link />
        <AskAgent icon-only :label="candidate.nickname" :reference="{ type: 'application', taskId, applicationId: candidate.applicationId }" />
        <el-button plain type="primary" :disabled="busy || !recruiting || !termsVersion" @click="select(candidate)">选定此人</el-button>
        <TaskOptions label="更多申请人操作" :user-id="candidate.applicantId" :user-name="candidate.nickname" user-label="举报申请人" />
      </div>
    </article>
  </section>
</template>

<style scoped>
.candidates { border-top: 1px solid var(--color-divider); padding-top: 20px; }
h2 { margin: 0; font-size: var(--font-size-base); }
h2 span { margin-left: 6px; color: var(--color-brand); }
.candidate { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 8px 16px; padding: 20px 0; }
.candidate + .candidate { border-top: 1px solid var(--color-divider); }
.candidate.focused { margin-inline: -12px; padding-inline: 12px; background: var(--color-surface-hover); border-radius: var(--radius-control); }
.candidate p { line-height: 1.75; margin: 0; padding-left: 54px; overflow-wrap: anywhere; }
.actions { grid-column: 2; grid-row: 1 / span 2; align-self: center; gap: 8px; }
.actions .el-button--primary.is-plain {
  --el-button-bg-color: var(--color-surface);
  --el-button-hover-bg-color: var(--color-brand-soft);
  --el-button-hover-text-color: var(--color-brand);
}
@container (max-width: 560px) {
  .candidate { grid-template-columns: minmax(0, 1fr); gap: 10px; padding: 16px 0; }
  .actions { grid-area: auto; justify-self: end; }
}
@media (max-width: 640px) {
  .candidate p { padding-left: 45px; }
}
</style>
