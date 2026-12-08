<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { approveContentReview, getContentReview, rejectContentReview } from '@/api/admin'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { contentReviewStatuses, reportTargets } from '@/constants/governance'
import AdminSnapshot from '@/components/admin/AdminSnapshot.vue'
import ReviewActions from '@/components/admin/ReviewActions.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const route = useRoute()
const id = computed(() => Number(route.params.id))
const { data, error, loading, load } = useRequest<Schema<'ReviewTicketView'>>()
const { busy, run } = useAction()

function reload() {
  return load(() => getContentReview(id.value))
}

async function review(reason?: string) {
  const ticketId = id.value
  if (await run(
    () => reason ? rejectContentReview(ticketId, { reason }) : approveContentReview(ticketId),
    reason ? '已驳回送审内容' : '已通过内容审核'
  )) await reload()
}

watch(id, reload, { immediate: true })
</script>

<template>
  <article class="stack">
    <nav class="detail-crumb" aria-label="审核导航">
      <router-link class="crumb-back" :to="{ name: 'admin-content-reviews' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回审核队列
      </router-link>
      <router-link
        v-if="data?.targetType === 'POST' && data.targetId"
        class="action-link"
        :to="{ name: 'admin-archived-post', params: { id: data.targetId } }"
      >
        查看帖子留档
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <template v-if="data">
        <el-card :header="`内容审核工单 #${id}`">
          <div class="stack">
            <el-descriptions :column="2" border>
              <el-descriptions-item label="审核对象">
                <div class="actions">
                  <DisplayLabel :value="data.targetType" :labels="reportTargets" :dot="false" />
                  <span class="mono muted">#{{ data.targetId }}</span>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="状态"><DisplayLabel :value="data.status" :labels="contentReviewStatuses" /></el-descriptions-item>
              <el-descriptions-item label="提交人"><span class="mono">#{{ data.authorId }}</span></el-descriptions-item>
              <el-descriptions-item label="提交时间"><span class="tabular">{{ formatDateTime(data.createdAt) }}</span></el-descriptions-item>
              <el-descriptions-item label="送审原因" :span="2">{{ data.hitReason }}</el-descriptions-item>
              <el-descriptions-item v-if="data.handlerId" label="审核人"><span class="mono">#{{ data.handlerId }}</span></el-descriptions-item>
              <el-descriptions-item v-if="data.handledAt" label="审核时间"><span class="tabular">{{ formatDateTime(data.handledAt) }}</span></el-descriptions-item>
              <el-descriptions-item v-if="data.decisionNote" label="审核说明" :span="2">{{ data.decisionNote }}</el-descriptions-item>
            </el-descriptions>
            <ReviewActions v-if="data.status === 'PENDING'" :busy="busy" :reason-limit="300" @approve="review()" @reject="review" />
          </div>
        </el-card>
        <el-card header="送审内容快照">
          <div class="stack">
            <AdminSnapshot :snapshot="data.textSnapshot" :target-type="data.targetType" />
            <div v-if="data.fileIds?.length" class="actions">
              <BusinessImage
                v-for="fileId in data.fileIds"
                :key="fileId"
                :src="`/api/v1/admin/content-reviews/${id}/images/${fileId}`"
                alt="送审图片"
                class="business-thumbnail"
              />
            </div>
          </div>
        </el-card>
      </template>
    </LoadState>
  </article>
</template>
