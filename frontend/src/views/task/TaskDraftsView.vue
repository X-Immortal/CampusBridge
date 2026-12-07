<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { deleteTaskDraft, listTaskDrafts } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { taskCategories } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

const session = useSessionStore()
const { data, loading, error, load } = useRequest<Schema<'TaskDraftView'>[]>()
const { busy, run } = useAction()

function reload() {
  if (session.identity?.verified) return load(listTaskDrafts)
}

async function remove(draft: Schema<'TaskDraftView'>) {
  if (!draft.id) return
  try {
    await ElMessageBox.confirm('删除后无法恢复这份草稿。', '删除草稿', { type: 'warning' })
  } catch {
    return
  }
  const id = draft.id
  if (await run(() => deleteTaskDraft(id), '草稿已删除')) await reload()
}

watch(() => session.identity?.verified, reload, { immediate: true })
</script>

<template>
  <section class="stack">
    <WorkspaceTaskNav />
    <div class="actions">
      <h1 class="section-title">草稿箱</h1>
      <router-link v-if="session.identity?.verified" :to="{ name: 'task-publish' }"><el-button type="primary">新建任务</el-button></router-link>
    </div>
    <div v-if="!session.identity?.verified" class="stack">
      <el-alert type="info" title="完成校园实名认证后可保存和发布任务草稿" :closable="false" />
      <router-link :to="{ name: 'account', query: { section: 'verification' } }">前往实名认证</router-link>
    </div>
    <LoadState v-else :loading="loading" :error="error" :empty="!data?.length" empty-text="暂无草稿" @retry="reload">
      <el-card v-for="draft in data" :key="draft.id">
        <div class="actions">
          <strong>{{ draft.title || '未命名草稿' }}</strong>
          <DisplayLabel :value="draft.category" :labels="taskCategories" />
          <span class="muted">更新于 {{ formatDateTime(draft.updatedAt) }}</span>
          <router-link :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }">继续编辑</router-link>
          <el-button link type="danger" :disabled="busy" @click="remove(draft)">删除</el-button>
        </div>
      </el-card>
    </LoadState>
  </section>
</template>
