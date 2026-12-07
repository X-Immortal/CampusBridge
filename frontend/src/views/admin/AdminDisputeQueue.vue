<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { claimDispute, listDisputes } from '@/api/admin'
import type { Query } from '@/api/types'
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
  const confirmed = await ElMessageBox.confirm('认领后由当前账号查阅材料并裁决争议，是否继续？', '认领争议', {
    confirmButtonText: '认领'
  }).then(() => true, () => false)
  if (!confirmed) return
  if (await run(() => claimDispute(id), '已认领争议')) {
    await router.push({ name: 'admin-dispute', params: { id } })
  } else {
    await reload()
  }
}
</script>

<template>
  <el-card>
    <div class="stack">
      <h1 class="section-title">履约争议</h1>
      <el-form inline>
        <el-form-item label="争议状态">
          <el-select v-model="status" class="admin-filter" @change="reset">
            <el-option v-for="(label, value) in disputeStatuses" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
      </el-form>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="id" empty-text="暂无匹配的履约争议">
          <el-table-column prop="id" label="争议编号" min-width="90" />
          <el-table-column prop="taskId" label="任务编号" min-width="90" />
          <el-table-column prop="reason" label="发起原因" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" min-width="95">
            <template #default="{ row }"><DisplayLabel :value="row.status" :labels="disputeStatuses" /></template>
          </el-table-column>
          <el-table-column label="处理人" min-width="90">
            <template #default="{ row }">{{ row.handlerId ?? '待认领' }}</template>
          </el-table-column>
          <el-table-column label="发起时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="110">
            <template #default="{ row }">
              <router-link
                v-if="row.handlerId && row.handlerId === session.identity?.id"
                :to="{ name: 'admin-dispute', params: { id: row.id } }"
              >查看材料</router-link>
              <el-button
                v-else-if="row.status === 'OPEN' && !row.handlerId" type="primary" link :disabled="busy" @click="claim(row.id)"
              >认领争议</el-button>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </div>
  </el-card>
</template>
