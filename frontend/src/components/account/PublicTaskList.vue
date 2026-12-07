<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { publicTasks } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { rewardTypes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const router = useRouter()
const page = ref(1)
const { data, loading, error, load } = useRequest<Result<'publicTasks'>>()
const reload = () => load(() => publicTasks(props.userId, { page: page.value, size: 10 }))
watch([() => props.userId, page], reload, { immediate: true })
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无公开发单记录" @retry="reload">
      <el-card v-for="item in data?.items" :key="item.id" shadow="never">
        <div class="actions">
          <router-link v-if="item.id && router.hasRoute('task-detail')" :to="{ name: 'task-detail', params: { taskId: item.id } }">{{ item.title }}</router-link>
          <span v-else>{{ item.title }}</span>
          <DisplayLabel :value="item.category" :labels="taskCategories" />
          <DisplayLabel :value="item.status" :labels="taskStatuses" />
          <DisplayLabel :value="item.rewardType" :labels="rewardTypes" />
          <span v-if="item.deadline" class="muted">截止 {{ formatDateTime(item.deadline) }}</span>
        </div>
      </el-card>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>
