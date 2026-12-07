<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { listUserReviews } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { fulfillmentRoles } from '@/constants/task'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const router = useRouter()
const page = ref(1)
const { data, loading, error, load } = useRequest<Result<'list'>>()
const reload = () => load(() => listUserReviews(props.userId, { page: page.value, size: 10 }))
watch([() => props.userId, page], reload, { immediate: true })
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无收到的评价" @retry="reload">
      <el-card v-for="item in data?.items" :key="item.id" shadow="never">
        <div class="actions">
          <BusinessImage v-if="item.reviewerAvatarUrl" :src="item.reviewerAvatarUrl" alt="评价者头像" class="person-avatar" :preview="false" />
          <router-link v-if="item.reviewerId" :to="{ name: 'user-profile', params: { userId: item.reviewerId } }">{{ item.reviewerNickname }}</router-link>
          <span v-else>{{ item.reviewerNickname }}</span>
          <el-tag v-if="item.reviewerVerified" type="success">已实名</el-tag>
          <el-rate :model-value="item.rating ?? 0" disabled show-score />
          <span class="muted">{{ formatDateTime(item.createdAt) }}</span>
        </div>
        <p v-if="item.taskTitle">
          <router-link v-if="item.taskId && router.hasRoute('task-detail')" :to="{ name: 'task-detail', params: { taskId: item.taskId } }">{{ item.taskTitle }}</router-link>
          <span v-else>{{ item.taskTitle }}</span>
          <span v-if="item.revieweeRole" class="muted"> · 评价{{ fulfillmentRoles[item.revieweeRole] }}</span>
        </p>
        <p v-if="item.comment" class="preserve-lines">{{ item.comment }}</p>
      </el-card>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>
