<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { claimDispute, listDisputes } from '@/api/admin'
import type { Query } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { useAction } from '@/composables/useRequest'
import { disputeStatuses } from '@/constants/governance'
import { useSessionStore } from '@/stores/session'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const router = useRouter()
const session = useSessionStore()
const status = ref<Query<'list_2'>['status']>('OPEN')
const { data, loading, error, page, reload, reset } = useAdminPage(page => listDisputes({ status: status.value, page }))
const { busy, run } = useAction()

async function claim(id: number) {
  const confirmed = await ElMessageBox.confirm('认领后由当前账号查阅履约材料并作出一次性终局裁决，是否继续？', '认领履约争议', {
    confirmButtonText: '确认认领', cancelButtonText: '取消'
  }).then(() => true, () => false)
  if (!confirmed) return
  if (await run(() => claimDispute(id), '已认领该争议')) {
    await router.push({ name: 'admin-dispute', params: { id } })
  } else {
    await reload()
  }
}
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">履约争议裁决</h1>
        <p class="page-subtitle">认领争议后可查阅完整交付凭证、履约历史与双方举证，作出一次性终局裁决</p>
      </div>
      <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 条</span>
    </header>

    <div class="surface-bar">
      <div class="actions" role="group" aria-label="争议状态">
        <button
          v-for="(label, value) in disputeStatuses"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': status === value }"
          @click="status = value as Query<'list_2'>['status']; reset()"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <el-card>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无匹配的履约争议">
          <el-table-column label="争议编号" width="100">
            <template #default="{ row }"><span class="mono">#{{ row.id }}</span></template>
          </el-table-column>
          <el-table-column label="关联任务" width="100">
            <template #default="{ row }"><span class="mono">#{{ row.taskId }}</span></template>
          </el-table-column>
          <el-table-column prop="reason" label="发起原因" min-width="200" show-overflow-tooltip />
          <el-table-column label="状态" width="105">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="disputeStatuses" /></template>
          </el-table-column>
          <el-table-column label="经办人" width="105">
            <template #default="{ row }">
              <span v-if="row.handlerId" class="mono">#{{ row.handlerId }}</span>
              <span v-else class="muted">待认领</span>
            </template>
          </el-table-column>
          <el-table-column label="发起时间" min-width="156">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="115" fixed="right">
            <template #default="{ row }">
              <router-link
                v-if="row.handlerId && row.handlerId === session.identity?.id"
                class="action-link"
                :to="{ name: 'admin-dispute', params: { id: row.id } }"
              >
                查看材料
              </router-link>
              <el-button
                v-else-if="row.status === 'OPEN' && !row.handlerId"
                type="primary"
                link
                :disabled="busy"
                @click="claim(row.id)"
              >
                认领争议
              </el-button>
              <span v-else class="muted">他人经办</span>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </el-card>
  </section>
</template>
