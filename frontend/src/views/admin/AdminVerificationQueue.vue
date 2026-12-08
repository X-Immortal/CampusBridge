<script setup lang="ts">
import { ref } from 'vue'
import { approveVerification, listPendingVerifications, rejectVerification } from '@/api/admin'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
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
    reason ? '已驳回实名认证申请' : '已通过实名认证'
  )
  if (success) {
    showDetails.value = false
    await reload()
  }
}
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">实名认证审核</h1>
        <p class="page-subtitle">核验学生真实姓名、学号与证明材料；通过后首次绑定学号自动发放 100 初始积分</p>
      </div>
      <span v-if="data?.total !== undefined" class="muted tabular">待审核 {{ data.total }} 条</span>
    </header>

    <el-card>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="当前没有待审核的实名申请">
          <el-table-column prop="realName" label="申请人" min-width="110" />
          <el-table-column label="学号" min-width="130">
            <template #default="{ row }"><span class="mono">{{ row.studentNumber }}</span></template>
          </el-table-column>
          <el-table-column prop="school" label="学校" min-width="140" />
          <el-table-column prop="department" label="院系" min-width="140" />
          <el-table-column label="提交时间" min-width="160">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" link @click="open(row)">审核材料</el-button>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </el-card>

    <el-dialog
      v-model="showDetails"
      title="实名申请材料核验"
      width="min(94vw, 640px)"
      destroy-on-close
      :close-on-click-modal="!busy"
      :show-close="!busy"
      :close-on-press-escape="!busy"
    >
      <div v-if="selected" class="stack">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="真实姓名">{{ selected.realName }}</el-descriptions-item>
          <el-descriptions-item label="用户编号"><span class="mono">#{{ selected.userId }}</span></el-descriptions-item>
          <el-descriptions-item label="学号"><span class="mono">{{ selected.studentNumber }}</span></el-descriptions-item>
          <el-descriptions-item label="状态"><DisplayLabel :value="selected.status" :labels="verificationStatuses" /></el-descriptions-item>
          <el-descriptions-item label="学校">{{ selected.school }}</el-descriptions-item>
          <el-descriptions-item label="院系">{{ selected.department ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="证明材料" :span="2">
            <BusinessImage v-if="selected.evidenceUrl" :src="selected.evidenceUrl" alt="实名证明" class="business-thumbnail" />
            <span v-else class="muted">暂无证明图片</span>
          </el-descriptions-item>
        </el-descriptions>
        <ReviewActions v-if="selected.status === 'PENDING'" :busy="busy" :reason-limit="200" @approve="review()" @reject="review" />
      </div>
    </el-dialog>
  </section>
</template>
