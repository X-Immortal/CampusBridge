<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAdminQueue, useCaseColumns } from '@/composables/useAdminPage'
import BackLink from '@/components/shared/BackLink.vue'
import { getDispute, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { disputeRulings, disputeStatuses } from '@/constants/governance'
import { taskRoles } from '@/constants/task'
import { useSessionStore } from '@/stores/session'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DisputeEvidence from '@/components/task/DisputeEvidence.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import DisputeRulingDialog from '@/components/admin/DisputeRulingDialog.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const route = useRoute()
const columns = useCaseColumns()
const returnToQueue = useAdminQueue('admin-disputes')
const session = useSessionStore()
const id = computed(() => String(route.params.id ?? ''))
const retainedNote = ref('')
const { data, loading, error, load } = useRequest<Schema<'DisputeView'> & {
  task: Awaited<ReturnType<typeof getTaskDetail>>
}>()
const reload = () => load(async () => {
  const detail = await getDispute(id.value)
  if (!detail.dispute?.taskId) throw new Error('未找到争议关联的任务')
  return { ...detail, task: await getTaskDetail(detail.dispute.taskId) }
})
const dispute = computed(() => data.value?.dispute)
const userNames = computed<Record<string, string>>(() => {
  const map: Record<string, string> = {}
  const task = data.value?.task
  if (task?.requesterId && task.requesterName) map[task.requesterId] = task.requesterName
  if (task?.providerId && task.providerName) map[task.providerId] = task.providerName
  return map
})

function reviewEvidence(note: string) {
  retainedNote.value = note
  void reload()
}

watch(id, () => {
  retainedNote.value = ''
  void reload()
}, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="争议导航">
      <BackLink :fallback="{ name: 'admin-disputes' }" label="返回争议队列" />
      <router-link v-if="dispute?.taskId" class="action-link" :to="{ name: 'admin-task', params: { taskId: dispute.taskId } }">
        查看原任务
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="data && dispute" class="stack">
        <section class="paper-surface task-subsection">
          <header class="task-subsection__heading">
            <h2>{{ data.task.title ? `履约争议 #${id} · ${data.task.title}` : `履约争议 #${id}` }}</h2>
            <div class="actions">
              <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
              <DisplayLabel v-if="dispute.ruling" :value="dispute.ruling" :labels="disputeRulings" />
            </div>
          </header>

          <div class="stack">
            <el-descriptions :column="columns" border>
              <el-descriptions-item label="关联任务">
                <router-link v-if="dispute.taskId" class="action-link mono" :to="{ name: 'admin-task', params: { taskId: dispute.taskId } }">
                  任务 #{{ dispute.taskId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="发起人">
                <div class="actions">
                  <DisplayLabel :value="dispute.initiatorRole" :labels="taskRoles" :dot="false" />
                  <router-link v-if="dispute.initiatorId" class="action-link" :to="{ name: 'admin-user', params: { userId: dispute.initiatorId } }">
                    {{ userNames[dispute.initiatorId] || `用户 #${dispute.initiatorId}` }}
                  </router-link>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="发起时间"><span class="tabular">{{ formatDateTime(dispute.createdAt) }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handlerId" label="经办人"><span class="mono">#{{ dispute.handlerId }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.handledAt" label="裁决时间"><span class="tabular">{{ formatDateTime(dispute.handledAt) }}</span></el-descriptions-item>
              <el-descriptions-item label="发起原因" :span="columns"><span class="preserve-lines">{{ dispute.reason }}</span></el-descriptions-item>
              <el-descriptions-item v-if="dispute.rulingNote" label="裁决说明" :span="columns"><span class="preserve-lines">{{ dispute.rulingNote }}</span></el-descriptions-item>
            </el-descriptions>


          </div>
        </section>

        <div class="paper-surface task-subsection">
          <strong>任务约定</strong>
          <p>发布者 {{ data.task.requesterName || '—' }} · 接单者 {{ data.task.providerName || '—' }}</p>
          <p>交付截止 {{ formatDateTime(data.task.deliveryDeadline) }}</p>
          <p class="preserve-lines">{{ data.task.description }}</p>
          <p class="preserve-lines">验收标准 {{ data.task.completionStandard }}</p>
        </div>
        <DisputeEvidence :images="data.images" :user-names="userNames" />
        <CompletionSubmissions :submissions="data.submissions" show-authors :user-names="userNames" />
        <FulfillmentHistory :negotiations="data.task.negotiations" :history="data.history" show-authors :user-names="userNames" />
        <div v-if="dispute.status === 'OPEN' && dispute.handlerId === session.identity?.id" class="admin-decision-bar">
          <DisputeRulingDialog :id="id" :evidence-version="data.evidenceVersion" :initial-note="retainedNote"
            :reward-type="data.task.rewardType" @decided="returnToQueue" @conflict="reviewEvidence" />
        </div>
      </div>
    </LoadState>
  </article>
</template>
