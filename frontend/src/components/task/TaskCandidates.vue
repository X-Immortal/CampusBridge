<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError } from '@/api/http'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { acceptApplication } from '@/api/task'
import { formatDateTime } from '@/composables/presentation'
import { applicationStatuses } from '@/constants/task'
import { useAction } from '@/composables/useRequest'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import TaskParticipant from './TaskParticipant.vue'

const props = defineProps<{ taskId: number; recruiting: boolean; items: Schema<'TaskCandidateView'>[] }>()
const emit = defineEmits<{ selected: []; refresh: [] }>()
const route = useRoute()
const focusId = computed(() => Number(route.query.applicant))
const { busy, run } = useAction()

function selectable(candidate: Schema<'TaskCandidateView'>) {
  return props.recruiting && candidate.status === 'PENDING' && candidate.verified
}

const waiting = computed(() => props.items.filter(selectable).sort((a, b) =>
  Number(b.applicantId === focusId.value) - Number(a.applicantId === focusId.value)))
const other = computed(() => props.items.filter(row => !selectable(row)))

async function select(candidate: Schema<'TaskCandidateView'>) {
  const taskId = props.taskId
  const id = candidate.applicationId
  if (!id) return
  try {
    await ElMessageBox.confirm(`选定 ${candidate.nickname || '该申请人'} 后任务立即开始，其他申请将结束。接单后双方均不能单方面解除合作。`, '确认接单者', {
      type: 'info', confirmButtonText: '选定并开始任务', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(async () => {
    try {
      await acceptApplication(taskId, id)
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) emit('refresh')
      throw error
    }
  }, '已选定接单者')) emit('selected')
}
</script>

<template>
  <section class="paper-surface task-subsection">
    <header class="task-subsection__heading">
      <h2>{{ recruiting ? '申请人' : '申请记录' }}</h2>
      <span v-if="recruiting" class="muted tabular">{{ waiting.length }} 人待选</span>
    </header>
    <p v-if="!items.length" class="muted">暂无人提交接单申请</p>
    <component :is="index && waiting.length ? 'details' : 'div'" v-for="(group, index) in [waiting, other]" v-show="group.length" :key="index" class="candidate-list"
      :open="other.some(item => item.applicantId === focusId)">
      <summary v-if="index && waiting.length" class="muted">其他申请（{{ group.length }}）</summary>
      <article v-for="candidate in group" :key="candidate.applicationId" class="candidate-row" :class="{ focused: candidate.applicantId === focusId }">
        <div class="candidate-row__top">
          <TaskParticipant
            role="APPLICANT"
            :user-id="candidate.applicantId"
            :name="candidate.nickname"
            :avatar-url="candidate.avatarUrl"
            :reputation="candidate"
          />
          <div class="actions">
            <span v-if="candidate.status === 'PENDING' && !selectable(candidate)" class="muted">
              {{ recruiting ? '暂不符合接单条件' : '招募已结束' }}
            </span>
            <DisplayLabel v-else-if="!selectable(candidate)" :value="candidate.status" :labels="applicationStatuses" />
            <ChatStartButton :peer-id="candidate.applicantId" :context="{ type: 'TASK', id: taskId }" size="small" link />
            <el-button
              v-if="selectable(candidate)"
              plain
              type="primary"
              size="small"
              :loading="busy"
              @click="select(candidate)"
            >
              选为接单者
            </el-button>
          </div>
        </div>
        <p class="preserve-lines candidate-row__msg">{{ candidate.message }}</p>
        <div class="candidate-row__foot">
          <span class="candidate-row__time tabular">申请于 {{ formatDateTime(candidate.createdAt) }}</span>
          <div class="actions">
            <ReportButton target-type="USER" :target-id="candidate.applicantId" />
          </div>
        </div>
      </article>
    </component>
  </section>
</template>

<style scoped>
summary { cursor: pointer; padding: 12px 0; }
.candidate-list .candidate-row.focused {
  box-shadow: inset 3px 0 var(--color-brand);
  background: var(--color-brand-soft);
  padding: 14px;
  border-radius: 6px;
}

.candidate-row {
  display: grid;
  gap: 10px;
  padding: 14px 0;
}

.candidate-row:first-child {
  padding-top: 0;
}

.candidate-row:last-child {
  padding-bottom: 0;
}

.candidate-row + .candidate-row {
  border-top: 1px solid var(--color-border-soft);
}

.candidate-row__top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.candidate-row__msg {
  margin: 0;
  padding-left: 52px;
  overflow-wrap: anywhere;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  line-height: 1.6;
}

.candidate-row__foot {
  padding-left: 52px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.candidate-row__time {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}
@media (max-width: 560px) {
  .candidate-row__top > .actions { width: 100%; justify-content: flex-end; }
  .candidate-row__msg, .candidate-row__foot { padding-left: 0; }
}
</style>
