<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref, watch } from 'vue'
import { listMyFulfillments } from '@/api/account'
import type { Query, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentRoles, fulfillmentStatuses, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

const role = ref<Query<'listMyFulfillments'>['role']>()
const page = ref(1)
const { data, loading, error, load } = useRequest<Schema<'PagedResultMyFulfillmentView'>>()

function reload() {
  return load(() => listMyFulfillments({ page: page.value, role: role.value || undefined }))
}

watch([role, page], reload, { immediate: true })
</script>

<template>
  <section class="stack">
    <WorkspaceTaskNav />
    <h1 class="section-title">我的履约</h1>
    <el-form inline>
      <el-form-item label="履约角色">
        <el-select v-model="role" clearable placeholder="全部" style="width: 150px" @change="page = 1">
          <el-option v-for="(label, value) in fulfillmentRoles" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
    </el-form>
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无履约" @retry="reload">
      <el-card v-for="{ fulfillment, task } in data?.items" :key="fulfillment?.id">
        <div class="stack">
          <div class="actions">
            <router-link v-if="fulfillment?.id" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } }">
              <strong>{{ task?.title || '履约详情' }} · #{{ fulfillment.id }}</strong>
            </router-link>
            <DisplayLabel :value="fulfillment?.status" :labels="fulfillmentStatuses" />
          </div>
          <div class="actions">
            <span class="muted">接单于 {{ formatDateTime(fulfillment?.acceptedAt) }}</span>
            <router-link v-if="task?.id" :to="{ name: 'task-detail', params: { taskId: task.id } }">查看任务</router-link>
            <DisplayLabel :value="task?.status" :labels="taskStatuses" />
          </div>
        </div>
      </el-card>
    </LoadState>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </section>
</template>
