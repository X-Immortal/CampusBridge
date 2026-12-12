<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAdminQueue, useCaseColumns } from '@/composables/useAdminPage'
import BackLink from '@/components/shared/BackLink.vue'
import { getReport, listReports } from '@/api/admin'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { reportStatuses, reportTargets } from '@/constants/governance'
import AdminSnapshot from '@/components/admin/AdminSnapshot.vue'
import ModerationDecisionPanel from '@/components/admin/ModerationDecisionPanel.vue'
import ReportDecisionDialog from '@/components/admin/ReportDecisionDialog.vue'
import ReportMessageSnapshot from '@/components/admin/ReportMessageSnapshot.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const route = useRoute()
const columns = useCaseColumns()
const returnToQueue = useAdminQueue('admin-reports')
const id = computed(() => Number(route.params.id))
const { data, error, loading, load } = useRequest<Schema<'ReportView'>>()
const counts = useRequest<number>()
const reload = () => load(() => getReport(id.value))
watch(data, report => {
  counts.data.value = undefined
  if (report?.status === 'PENDING' && report.targetType && report.targetId) {
    void counts.load(async () => (await listReports({
      status: 'PENDING', targetType: report.targetType, targetId: report.targetId, page: 1, size: 1
    })).total ?? 0)
  }
})
const targetLabel = computed(() => {
  const snapshot = data.value?.evidenceSnapshot
  const text = snapshot?.title ?? snapshot?.nickname ?? snapshot?.postTitle
  return typeof text === 'string' ? text : `${data.value?.targetType ? reportTargets[data.value.targetType] : '对象'} #${data.value?.targetId ?? '—'}`
})
const archiveId = computed(() => {
  if (data.value?.targetType === 'POST') return data.value.targetId
  const postId = data.value?.evidenceSnapshot?.postId
  if (data.value?.targetType === 'REPLY' && typeof postId === 'number') return postId
  return undefined
})

watch(id, reload, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="举报证据导航">
      <BackLink :fallback="{ name: 'admin-reports' }" label="返回举报列表" />
      <router-link v-if="data?.id === id && archiveId" class="action-link" :to="{ name: 'admin-archived-post', params: { id: archiveId } }">
        查看帖子留档
      </router-link>
      <router-link v-else-if="data?.id === id && data.targetType === 'TASK' && data.targetId" class="action-link" :to="{ name: 'admin-task', params: { taskId: data.targetId } }">
        查看任务页面
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="data" class="stack">
        <section class="paper-surface task-subsection">
          <header class="task-subsection__heading">
            <h2>举报工单 #{{ id }}</h2>
            <DisplayLabel :value="data.status" :labels="reportStatuses" />
          </header>
          <div class="stack">
            <el-descriptions :column="columns" border>
              <el-descriptions-item label="举报目标">
                <div class="actions">
                  <DisplayLabel :value="data.targetType" :labels="reportTargets" :dot="false" />
                  <span class="mono muted">#{{ data.targetId }}</span>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="举报时间">
                <span class="tabular">{{ formatDateTime(data.createdAt) }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="举报人">
                <router-link v-if="data.reporterId" class="action-link mono" :to="{ name: 'admin-user', params: { userId: data.reporterId } }">
                  用户 #{{ data.reporterId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="被举报人">
                <router-link v-if="data.targetOwnerId" class="action-link mono" :to="{ name: 'admin-user', params: { userId: data.targetOwnerId } }">
                  用户 #{{ data.targetOwnerId }}
                </router-link>
                <span v-else class="muted">—</span>
              </el-descriptions-item>
              <el-descriptions-item label="举报原因" :span="columns">{{ data.reason }}</el-descriptions-item>
              <el-descriptions-item label="补充描述" :span="columns">
                <span class="preserve-lines">{{ data.description || '—' }}</span>
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </section>

        <section class="paper-surface task-subsection">
          <header class="task-subsection__heading">
            <h2>举报时的证据快照</h2>
          </header>
          <div class="stack">
            <AdminSnapshot :snapshot="data.evidenceSnapshot" :target-type="data.targetType" />
            <ReportMessageSnapshot
              v-if="data.targetType === 'MESSAGE' && data.evidenceSnapshot"
              :report-id="id" :snapshot="data.evidenceSnapshot" :files="data.evidenceFileIds"
            />
            <div v-else-if="data.evidenceFileIds?.length" class="actions">
              <BusinessImage
                v-for="fileId in data.evidenceFileIds" :key="fileId"
                :src="`/api/v1/admin/reports/${id}/images/${fileId}`" alt="举报证据图片" class="business-thumbnail"
              />
            </div>
          </div>
        </section>

        <div v-if="data.status === 'PENDING'" class="admin-decision-bar">
          <ReportDecisionDialog :id="id" :target-label="targetLabel" :target-type="data.targetType" :owner-id="data.targetOwnerId" :pending-count="counts.data.value" @decided="returnToQueue" @conflict="reload" />
        </div>
        <ModerationDecisionPanel v-if="data.moderationDecisionId" :id="data.moderationDecisionId" />
      </div>
    </LoadState>
  </article>
</template>
