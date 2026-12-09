<script setup lang="ts">
import { ref, watch } from 'vue'
import { Search } from '@lucide/vue'
import { approveVerification, listVerifications, rejectVerification } from '@/api/admin'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { useAction } from '@/composables/useRequest'
import { verificationStatuses } from '@/constants/account'
import ReviewActions from '@/components/admin/ReviewActions.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

type VerificationStatus = Query<'listVerifications'>['status']

const status = ref<VerificationStatus>('PENDING')
const keyword = ref('')
const submittedKeyword = ref('')
const { data, loading, error, page, reload, reset } = useAdminPage(page => listVerifications({
  status: status.value,
  keyword: submittedKeyword.value || undefined,
  page
}))
const { busy, run } = useAction()
const selected = ref<Schema<'VerificationDetail'>>()
const showDetails = ref(false)

const statusTabs: { value: VerificationStatus; label: string }[] = [
  { value: 'PENDING', label: verificationStatuses.PENDING },
  { value: 'VERIFIED', label: verificationStatuses.VERIFIED },
  { value: 'REJECTED', label: verificationStatuses.REJECTED },
  { value: undefined, label: '全部记录' }
]

watch([status, submittedKeyword], reset)

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
}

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
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">实名认证审核</h1>
        <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 条</span>
      </div>
      <div class="verif-filters">
        <div class="segment-group" role="group" aria-label="实名状态筛选">
          <button
            v-for="tab in statusTabs"
            :key="tab.label"
            type="button"
            class="segment-btn"
            :class="{ 'is-active': status === tab.value }"
            @click="status = tab.value"
          >
            {{ tab.label }}
          </button>
        </div>
        <form class="verif-search" @submit.prevent="submitSearch">
          <el-input v-model="keyword" size="small" placeholder="搜索昵称、学校或院系…" clearable @clear="clearSearch">
            <template #prefix><Search :size="14" aria-hidden="true" /></template>
          </el-input>
        </form>
      </div>
    </div>

    <section class="paper-surface task-subsection">
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="当前筛选下没有实名认证记录">
          <el-table-column prop="realName" label="申请人" min-width="110" />
          <el-table-column label="学号" min-width="130">
            <template #default="{ row }"><span class="mono">{{ row.studentNumber }}</span></template>
          </el-table-column>
          <el-table-column prop="school" label="学校" min-width="130" />
          <el-table-column prop="department" label="院系" min-width="130" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="verificationStatuses" /></template>
          </el-table-column>
          <el-table-column label="提交时间" min-width="150">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" link @click="open(row)">{{ row.status === 'PENDING' ? '审核材料' : '查看详情' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </section>

    <el-dialog
      v-model="showDetails"
      append-to-body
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
          <el-descriptions-item label="用户主页">
            <router-link v-if="selected.userId" class="action-link mono" :to="{ name: 'user-profile', params: { userId: selected.userId } }">
              用户 #{{ selected.userId }}
            </router-link>
            <span v-else class="muted">—</span>
          </el-descriptions-item>
          <el-descriptions-item label="学号"><span class="mono">{{ selected.studentNumber }}</span></el-descriptions-item>
          <el-descriptions-item label="状态"><DisplayLabel :value="selected.status" :labels="verificationStatuses" /></el-descriptions-item>
          <el-descriptions-item label="学校">{{ selected.school }}</el-descriptions-item>
          <el-descriptions-item label="院系">{{ selected.department ?? '—' }}</el-descriptions-item>
          <el-descriptions-item v-if="selected.rejectReason" label="驳回原因" :span="2">
            {{ selected.rejectReason }}
          </el-descriptions-item>
          <el-descriptions-item label="证明材料" :span="2">
            <BusinessImage v-if="selected.evidenceUrl" :src="selected.evidenceUrl" alt="实名证明" fit="contain" class="business-thumbnail" />
            <span v-else class="muted">暂无证明图片</span>
          </el-descriptions-item>
        </el-descriptions>
        <ReviewActions v-if="selected.status === 'PENDING'" :busy="busy" :reason-limit="200" @approve="review()" @reject="review" />
      </div>
    </el-dialog>
  </section>
</template>

<style scoped>
.verif-filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.verif-search {
  width: 210px;
  max-width: 100%;
}
</style>
