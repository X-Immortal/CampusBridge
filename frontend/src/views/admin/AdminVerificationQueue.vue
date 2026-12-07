<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref } from 'vue'
import { approveVerification, listPendingVerifications, rejectVerification } from '@/api/admin'
import type { Schema } from '@/api/types'
import { useAdminPage } from '@/composables/useAdminPage'
import { useAction } from '@/composables/useRequest'
import { verificationStatuses } from '@/constants/account'
import ReviewActions from '@/components/admin/ReviewActions.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const { data, loading, error, page, reload } = useAdminPage(page => listPendingVerifications({ page }))
const { busy, run } = useAction()
const selected = ref<Schema<'VerificationDetail'>>()
const showDetails = ref(false)

function open(item: Schema<'VerificationDetail'>) {
  selected.value = item
  showDetails.value = true
}

async function review(reason?: string) {
  const id = selected.value?.id
  if (!id) return
  const success = await run(
    () => reason ? rejectVerification(id, { reason }) : approveVerification(id),
    reason ? '已驳回认证申请' : '已通过实名认证'
  )
  if (success) {
    showDetails.value = false
    await reload()
  }
}
</script>

<template>
  <el-card class="stack">
    <h1 class="section-title">实名认证审核</h1>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无待审核的实名申请">
        <el-table-column prop="realName" label="申请人" min-width="110" />
        <el-table-column prop="studentNumber" label="学号" min-width="120" />
        <el-table-column prop="school" label="学校" min-width="140" />
        <el-table-column prop="department" label="院系" min-width="140" />
        <el-table-column label="提交时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }"><el-button link type="primary" @click="open(row)">审核材料</el-button></template>
        </el-table-column>
      </el-table>
    </LoadState>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    <el-dialog
      v-model="showDetails" title="实名申请材料" width="min(94vw, 640px)"
      destroy-on-close :close-on-click-modal="!busy" :show-close="!busy" :close-on-press-escape="!busy"
    >
      <div v-if="selected" class="stack">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="申请人">{{ selected.realName }}</el-descriptions-item>
          <el-descriptions-item label="用户编号">{{ selected.userId }}</el-descriptions-item>
          <el-descriptions-item label="学号">{{ selected.studentNumber }}</el-descriptions-item>
          <el-descriptions-item label="学校">{{ selected.school }}</el-descriptions-item>
          <el-descriptions-item label="院系">{{ selected.department ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="状态"><DisplayLabel :value="selected.status" :labels="verificationStatuses" /></el-descriptions-item>
          <el-descriptions-item label="证明">
            <BusinessImage v-if="selected.evidenceUrl" :src="selected.evidenceUrl" alt="实名证明" class="business-thumbnail" />
            <span v-else>暂无证明图片</span>
          </el-descriptions-item>
        </el-descriptions>
        <ReviewActions v-if="selected.status === 'PENDING'" :busy="busy" :reason-limit="200" @approve="review()" @reject="review" />
      </div>
    </el-dialog>
  </el-card>
</template>
