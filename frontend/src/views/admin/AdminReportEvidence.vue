<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getReport } from '@/api/admin'
import type { Schema } from '@/api/types'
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
const id = computed(() => Number(route.params.id))
const { data, error, loading, load } = useRequest<Schema<'ReportView'>>()
const reload = () => load(() => getReport(id.value))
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
    <div class="actions">
      <router-link
        v-if="data?.id === id && data?.targetType && data.targetId"
        :to="{
          name: 'admin-report-target', params: { targetType: data.targetType, targetId: data.targetId },
          query: { status: route.query.status }
        }"
      >返回该目标的举报</router-link>
      <router-link v-else :to="{ name: 'admin-reports' }">返回举报目标</router-link>
      <router-link v-if="data?.id === id && archiveId" :to="{ name: 'admin-archived-post', params: { id: archiveId } }">
        查看帖子留档
      </router-link>
    </div>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <template v-if="data">
        <el-card :header="`举报 #${id}`">
          <div class="stack">
            <el-descriptions :column="1" border>
              <el-descriptions-item label="目标"><DisplayLabel :value="data.targetType" :labels="reportTargets" /> #{{ data.targetId }}</el-descriptions-item>
              <el-descriptions-item label="状态"><DisplayLabel :value="data.status" :labels="reportStatuses" /></el-descriptions-item>
              <el-descriptions-item label="举报人">{{ data.reporterId }}</el-descriptions-item>
              <el-descriptions-item label="被举报人">{{ data.targetOwnerId }}</el-descriptions-item>
              <el-descriptions-item label="举报时间">{{ formatDateTime(data.createdAt) }}</el-descriptions-item>
              <el-descriptions-item label="举报原因">{{ data.reason }}</el-descriptions-item>
              <el-descriptions-item label="补充描述"><span class="preserve-lines">{{ data.description }}</span></el-descriptions-item>
            </el-descriptions>
            <ReportDecisionDialog v-if="data.status === 'PENDING'" :id="id" @decided="reload" />
          </div>
        </el-card>
        <el-card header="举报时的证据快照">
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
        </el-card>
        <ModerationDecisionPanel v-if="data.moderationDecisionId" :id="data.moderationDecisionId" />
      </template>
    </LoadState>
  </article>
</template>
