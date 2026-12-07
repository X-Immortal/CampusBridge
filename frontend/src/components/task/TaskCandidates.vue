<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { acceptApplication, listApplications } from '@/api/task'
import { applicationStatuses } from '@/constants/task'
import { useAction, useRequest } from '@/composables/useRequest'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import TaskParticipant from './TaskParticipant.vue'

const props = defineProps<{ taskId: number; recruiting: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const { data, loading, error, load } = useRequest<Schema<'TaskCandidateView'>[]>()
const { busy, run } = useAction()

function reload() {
  return load(() => listApplications(props.taskId))
}

async function select(candidate: Schema<'TaskCandidateView'>) {
  const id = candidate.applicationId
  if (!id) return
  try {
    await ElMessageBox.confirm(`选定 ${candidate.nickname || '该申请人'} 后将开始履约。`, '确认接单者', { type: 'info' })
  } catch {
    return
  }
  if (await run(() => acceptApplication(props.taskId, id), '已选定接单者')) emit('updated')
}

watch(() => props.taskId, reload, { immediate: true })
</script>

<template>
  <el-card>
    <template #header>接单申请</template>
    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="暂无接单申请" @retry="reload">
      <div class="stack">
        <article v-for="candidate in data" :key="candidate.applicationId" class="stack">
          <div class="actions">
            <BusinessImage v-if="candidate.avatarUrl" :src="candidate.avatarUrl" :alt="candidate.nickname" :preview="false" style="width: 40px; height: 40px; border-radius: 50%" />
            <TaskParticipant :user-id="candidate.applicantId" :name="candidate.nickname" :reputation="candidate" />
            <DisplayLabel :value="candidate.status" :labels="applicationStatuses" />
            <el-button v-if="recruiting && candidate.status === 'PENDING'" type="primary" :disabled="busy" @click="select(candidate)">
              选为接单者
            </el-button>
          </div>
          <div class="preserve-lines">{{ candidate.message }}</div>
          <small class="muted">申请于 {{ formatDateTime(candidate.createdAt) }}</small>
          <el-divider />
        </article>
      </div>
    </LoadState>
  </el-card>
</template>
