<script setup lang="ts">
import { computed, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { acceptApplication, listApplications } from '@/api/task'
import { formatDateTime } from '@/composables/presentation'
import { applicationStatuses } from '@/constants/task'
import { useAction, useRequest } from '@/composables/useRequest'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskParticipant from './TaskParticipant.vue'

const props = defineProps<{ taskId: number; recruiting: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const { data, loading, error, load } = useRequest<Schema<'TaskCandidateView'>[]>()
const { busy, run } = useAction()

function selectable(candidate: Schema<'TaskCandidateView'>) {
  return props.recruiting && candidate.status === 'PENDING' && candidate.verified
}

const waiting = computed(() => (data.value ?? []).filter(selectable))
const other = computed(() => (data.value ?? []).filter(row => !selectable(row)))

function reload() {
  return load(() => listApplications(props.taskId))
}

async function select(candidate: Schema<'TaskCandidateView'>) {
  const id = candidate.applicationId
  if (!id) return
  try {
    await ElMessageBox.confirm(`选定 ${candidate.nickname || '该申请人'} 后任务立即开始，其他申请将结束。接单后双方均不能单方面解除合作。`, '确认接单者', {
      type: 'info', confirmButtonText: '选定并开始任务', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(() => acceptApplication(props.taskId, id), '已选定接单者')) emit('updated')
}

watch([() => props.taskId, () => props.recruiting], reload, { immediate: true })
</script>

<template>
  <section class="paper-surface task-subsection">
    <header class="task-subsection__heading">
      <h2>{{ recruiting ? '申请人' : '申请记录' }}</h2>
      <span v-if="recruiting && data" class="muted tabular">{{ waiting.length }} 人待选</span>
    </header>
    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="暂无人提交接单申请" @retry="reload">
      <div v-for="(group, index) in [waiting, other]" :key="index" class="candidate-list">
        <h3 v-if="recruiting && index === 1 && group.length" class="muted">其他申请</h3>
        <article v-for="candidate in group" :key="candidate.applicationId" class="candidate-row">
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
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.candidate-list {
  display: grid;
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
</style>
