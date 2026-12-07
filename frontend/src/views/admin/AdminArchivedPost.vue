<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getArchivedPost, listArchivedReplies } from '@/api/admin'
import type { Schema } from '@/api/types'
import { useAdminPage } from '@/composables/useAdminPage'
import { useRequest } from '@/composables/useRequest'
import { postCategories, postStatuses, replyStatuses } from '@/constants/community'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const route = useRoute()
const id = computed(() => Number(route.params.id))
const { data, error, loading, load } = useRequest<Schema<'PostDetailView'>>()
const replies = useAdminPage(page => listArchivedReplies(id.value, { page }))
const reloadPost = () => load(() => getArchivedPost(id.value))

watch(id, reloadPost, { immediate: true })
watch(id, replies.reset)
</script>

<template>
  <article class="stack">
    <div class="actions">
      <router-link :to="{ name: 'admin-content-reviews' }">返回内容审核</router-link>
      <router-link :to="{ name: 'admin-reports' }">返回举报目标</router-link>
    </div>
    <LoadState :loading="loading" :error="error" @retry="reloadPost">
      <el-card v-if="data?.post" :header="data.post.title ?? '帖子留档'">
        <div class="stack">
          <div class="actions">
            <DisplayLabel :value="data.post.category" :labels="postCategories" />
            <DisplayLabel :value="data.post.status" :labels="postStatuses" />
            <span class="muted">{{ data.post.authorName ?? data.post.authorId }} · {{ formatDateTime(data.post.createdAt) }}</span>
          </div>
          <div class="preserve-lines">{{ data.post.content }}</div>
          <div v-if="data.images?.length" class="actions">
            <BusinessImage
              v-for="image in data.images" :key="image.id"
              :src="image.fileUrl" :alt="image.fileName ?? '帖子图片'" class="business-thumbnail"
            />
          </div>
          <el-descriptions v-if="data.acceptedReplyId" title="已采纳的回复" :column="1" border>
            <el-descriptions-item label="回复编号">{{ data.acceptedReplyId }}</el-descriptions-item>
            <el-descriptions-item v-if="data.acceptedReply" label="回复内容">
              <span class="preserve-lines">{{ data.acceptedReply.content }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>
      </el-card>
    </LoadState>
    <el-card header="回复记录">
      <div class="stack">
        <LoadState :loading="replies.loading.value" :error="replies.error.value" @retry="replies.reload">
          <el-table :data="replies.data.value?.items ?? []" row-key="id" empty-text="暂无回复记录">
            <el-table-column prop="id" label="编号" width="80" />
            <el-table-column prop="authorName" label="回复人" min-width="110" />
            <el-table-column label="回复" min-width="200">
              <template #default="{ row }">
                <div class="preserve-lines">{{ row.content }}</div>
                <span v-if="row.parentReplyId" class="muted">回复 #{{ row.parentReplyId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" min-width="95">
              <template #default="{ row }"><DisplayLabel :value="row.status" :labels="replyStatuses" /></template>
            </el-table-column>
            <el-table-column label="发表时间" min-width="170">
              <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
        </LoadState>
        <PagePagination v-model="replies.page.value" :total="replies.data.value?.total" :size="replies.data.value?.size" />
      </div>
    </el-card>
  </article>
</template>
