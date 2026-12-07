<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { listContent } from '@/api/discovery'
import type { Query, Result, Schema } from '@/api/types'
import { contentSorts, contentTypes, postCategories } from '@/constants/community'
import { taskCategories } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import LoadState from '@/components/shared/LoadState.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const router = useRouter()
const page = ref(1)
const filters = reactive<Query<'listContent'>>({ keyword: '', itemTypes: [], sortBy: 'CREATED_AT' })
const applied = ref<Query<'listContent'>>({ sortBy: 'CREATED_AT' })
const { data, loading, error, load } = useRequest<Result<'listContent'>>()
const reload = () => load(() => listContent({ ...applied.value, page: page.value, size: 12 }))
watch([page, applied], reload, { immediate: true })

function search() {
  applied.value = {
    keyword: filters.keyword || undefined,
    itemTypes: filters.itemTypes?.length ? [...filters.itemTypes] : undefined,
    sortBy: filters.sortBy
  }
  page.value = 1
}

function itemRoute(item: Schema<'ContentItemView'>) {
  if (item.itemType === 'TASK' && item.sourceId && router.hasRoute('task-detail')) {
    return { name: 'task-detail', params: { taskId: item.sourceId } }
  }
  if (item.itemType === 'POST' && item.sourceId && router.hasRoute('post-detail')) {
    return { name: 'post-detail', params: { postId: item.sourceId } }
  }
}
</script>

<template>
  <el-card>
    <div class="stack">
      <h2 class="section-title">综合内容流</h2>
      <el-form inline :model="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model.trim="filters.keyword" clearable placeholder="搜索任务或帖子" />
        </el-form-item>
        <el-form-item label="内容类型">
          <el-select v-model="filters.itemTypes" multiple clearable placeholder="全部" style="width: 12rem">
            <el-option v-for="(label, value) in contentTypes" :key="value" :value="value" :label="label" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-select v-model="filters.sortBy" style="width: 9rem">
            <el-option v-for="(label, value) in contentSorts" :key="value" :value="value" :label="label" />
          </el-select>
        </el-form-item>
        <el-button type="primary" native-type="submit">搜索</el-button>
      </el-form>
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有符合条件的内容" @retry="reload">
        <el-card v-for="item in data?.items" :key="`${item.itemType}-${item.sourceId}`" shadow="never">
          <div class="actions">
            <router-link v-if="itemRoute(item)" :to="itemRoute(item)!">{{ item.title }}</router-link>
            <strong v-else>{{ item.title }}</strong>
            <DisplayLabel :value="item.itemType" :labels="contentTypes" />
            <DisplayLabel :value="item.category" :labels="item.itemType === 'TASK' ? taskCategories : postCategories" />
          </div>
          <p class="preserve-lines">{{ item.summary }}</p>
          <div class="actions muted">
            <router-link v-if="item.authorId" :to="{ name: 'user-profile', params: { userId: item.authorId } }">{{ item.authorName }}</router-link>
            <ChatStartButton v-if="item.itemType && item.sourceId" :peer-id="item.authorId" :context="{ type: item.itemType, id: item.sourceId }" />
            <span v-if="item.createdAt">{{ formatDateTime(item.createdAt) }}</span>
            <span v-if="item.rewardType === 'POINTS'">{{ item.rewardAmount }} 积分</span>
            <span v-else-if="item.rewardType === 'OFFLINE'">{{ item.rewardDescription }}</span>
          </div>
        </el-card>
      </LoadState>
      <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
    </div>
  </el-card>
</template>
