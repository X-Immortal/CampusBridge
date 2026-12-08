<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getArchivedPost, listArchivedReplies } from '@/api/admin'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { useRequest } from '@/composables/useRequest'
import { postStatuses, replyStatuses } from '@/constants/community'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const route = useRoute()
const router = useRouter()
const id = computed(() => Number(route.params.id))
const { data, error, loading, load } = useRequest<Schema<'PostDetailView'>>()
const replies = useAdminPage(page => listArchivedReplies(id.value, { page }))
const reloadPost = () => load(() => getArchivedPost(id.value))

function goBack() {
  if (window.history.length > 1) router.back()
  else void router.push({ name: 'admin-content-reviews' })
}

watch(id, reloadPost, { immediate: true })
watch(id, replies.reset)
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="帖子留档导航">
      <button type="button" class="crumb-back back-btn" @click="goBack">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回上一页
      </button>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reloadPost">
      <section v-if="data?.post" class="paper-surface task-subsection">
        <header class="task-subsection__heading">
          <h2>{{ data.post.title ?? '帖子留档' }}</h2>
          <DisplayLabel :value="data.post.status" :labels="postStatuses" />
        </header>

        <div class="stack">
          <div class="actions">
            <router-link
              v-if="data.post.authorId"
              class="action-link"
              :to="{ name: 'user-profile', params: { userId: data.post.authorId } }"
            >
              {{ data.post.authorName ?? `用户 #${data.post.authorId}` }}
            </router-link>
            <span v-else class="muted">{{ data.post.authorName }}</span>
            <span class="muted tabular">发布于 {{ formatDateTime(data.post.createdAt) }}</span>
            <span v-for="tag in data.post.tags" :key="tag" class="cb-badge cb-badge--neutral">#{{ tag }}</span>
          </div>

          <div class="preserve-lines prose-text">{{ data.post.content }}</div>

          <div v-if="data.images?.length" class="actions">
            <BusinessImage
              v-for="image in data.images" :key="image.id"
              :src="image.fileUrl" :alt="image.fileName ?? '帖子图片'" class="business-thumbnail"
            />
          </div>

          <el-descriptions v-if="data.acceptedReplyId" title="已采纳的回复" :column="1" border>
            <el-descriptions-item label="回复编号"><span class="mono">#{{ data.acceptedReplyId }}</span></el-descriptions-item>
            <el-descriptions-item v-if="data.acceptedReply" label="回复内容">
              <span class="preserve-lines">{{ data.acceptedReply.content }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>
      </section>
    </LoadState>

    <section class="paper-surface task-subsection">
      <header class="task-subsection__heading">
        <h2>回复记录</h2>
        <span v-if="replies.data.value?.total !== undefined" class="muted tabular">共 {{ replies.data.value.total }} 条</span>
      </header>
      <div class="stack">
        <LoadState :loading="replies.loading.value" :error="replies.error.value" @retry="replies.reload">
          <el-table :data="replies.data.value?.items ?? []" row-key="id" empty-text="暂无回复记录">
            <el-table-column label="编号" width="80">
              <template #default="{ row }"><span class="mono">#{{ row.id }}</span></template>
            </el-table-column>
            <el-table-column label="回复人" min-width="110">
              <template #default="{ row }">
                <router-link v-if="row.authorId" class="action-link" :to="{ name: 'user-profile', params: { userId: row.authorId } }">
                  {{ row.authorName || `#${row.authorId}` }}
                </router-link>
                <span v-else>{{ row.authorName || '—' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="回复内容" min-width="220">
              <template #default="{ row }">
                <div class="preserve-lines">{{ row.content }}</div>
                <span v-if="row.parentReplyId" class="muted">回复 #{{ row.parentReplyId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }"><DisplayLabel :value="row.status" :labels="replyStatuses" /></template>
            </el-table-column>
            <el-table-column label="发表时间" min-width="160">
              <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
            </el-table-column>
          </el-table>
        </LoadState>
        <PagePagination v-model="replies.page.value" :total="replies.data.value?.total" :size="replies.data.value?.size" />
      </div>
    </section>
  </article>
</template>

<style scoped>
.back-btn {
  border: 0;
  background: transparent;
}
</style>
