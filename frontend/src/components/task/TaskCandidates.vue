<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError } from '@/api/http'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { acceptApplication } from '@/api/task'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { applicationStatuses } from '@/constants/task'
import { useAction } from '@/composables/useRequest'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import TaskOptions from './TaskOptions.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import TaskByline from './TaskByline.vue'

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
  <section class="candidates">
    <h2>{{ recruiting ? '待选申请' : '申请记录' }} <span>{{ recruiting ? waiting.length : items.length }}</span></h2>
    <p v-if="!items.length" class="muted">暂无人提交接单申请</p>
    <component :is="index && waiting.length ? 'details' : 'div'" v-for="(group, index) in [waiting, other]" v-show="group.length" :key="index"
      :open="other.some(item => item.applicantId === focusId)">
      <summary v-if="index && waiting.length">其他申请（{{ group.length }}）</summary>
      <article v-for="candidate in group" :key="candidate.applicationId" class="candidate" :class="{ focused: candidate.applicantId === focusId }">
        <TaskByline role="APPLICANT" :user-id="candidate.applicantId" :name="candidate.nickname" :avatar-url="candidate.avatarUrl" :reputation="candidate"
          :note="formatRelativeTime(candidate.createdAt) + ' 申请'">
          <ChatStartButton :peer-id="candidate.applicantId" :context="{ type: 'TASK', id: taskId }" link />
          <TaskOptions label="更多申请人操作" :user-id="candidate.applicantId" user-label="举报申请人" />
        </TaskByline>
        <div class="reply">
          <p class="preserve-lines" :title="formatDateTime(candidate.createdAt)">{{ candidate.message }}</p>
          <el-button v-if="selectable(candidate)" plain type="primary" :disabled="busy" @click="select(candidate)">选为接单者</el-button>
          <span v-else-if="candidate.status === 'PENDING'" class="muted">{{ recruiting ? '暂不符合接单条件' : '招募已结束' }}</span>
          <DisplayLabel v-else :value="candidate.status" :labels="applicationStatuses" />
        </div>
      </article>
    </component>
  </section>
</template>

<style scoped>
.candidates { border-top: 1px solid var(--color-divider); padding-top: 20px; }
h2 { margin: 0; font-size: var(--font-size-base); }
h2 span { margin-left: 6px; color: var(--color-brand); }
.candidate { display: grid; gap: 8px; padding: 20px 0; }
.candidate + .candidate, details { border-top: 1px solid var(--color-divider); }
.candidate.focused { margin-inline: -12px; padding-inline: 12px; background: var(--color-surface-hover); border-radius: var(--radius-control); }
.candidate :deep(.actions) { gap: 8px; margin-right: -6px; }
.reply { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; padding-left: 54px; }
.reply p { line-height: 1.75; margin: 0; }
.reply > :last-child { flex: none; }
summary { margin-top: 16px; }
@media (max-width: 640px) {
  .reply { padding-left: 45px; display: grid; justify-content: stretch; }
  .reply > :last-child { justify-self: end; }
}
</style>
