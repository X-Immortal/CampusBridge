<script setup lang="ts">
import { watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { FileEdit, Plus, Trash2 } from '@lucide/vue'
import { deleteTaskDraft, listTaskDrafts } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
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
    await ElMessageBox.confirm('删除后无法恢复这份草稿。', '删除草稿', {
      type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
    })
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
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">草稿箱</h1>
        <p class="page-subtitle">未发布的个人任务草稿，不冻结积分、不进入公开大厅</p>
      </div>
      <router-link v-if="session.identity?.verified" :to="{ name: 'task-publish' }">
        <el-button type="primary">
          <Plus :size="15" style="margin-right: 4px" aria-hidden="true" />
          新建任务
        </el-button>
      </router-link>
    </header>

    <WorkspaceTaskNav />

    <el-card v-if="!session.identity?.verified">
      <div class="actions">
        <span>完成校园实名认证后可保存和发布任务草稿。</span>
        <router-link :to="{ name: 'account', query: { section: 'verification' } }">
          <el-button type="primary" size="small">前往实名认证</el-button>
        </router-link>
      </div>
    </el-card>

    <LoadState v-else :loading="loading" :error="error" :empty="!data?.length" empty-text="当前没有保存的任务草稿" @retry="reload">
      <div class="draft-list">
        <article v-for="draft in data" :key="draft.id" class="draft-card">
          <div class="draft-card__main">
            <div class="actions">
              <DisplayLabel :value="draft.category" :labels="taskCategories" :dot="false" />
              <strong class="draft-card__title">{{ draft.title || '未命名草稿' }}</strong>
            </div>
            <span class="muted tabular">最近更新于 {{ formatDateTime(draft.updatedAt) }}</span>
          </div>
          <div class="actions">
            <router-link :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }">
              <el-button size="small" type="primary" plain>
                <FileEdit :size="14" style="margin-right: 4px" aria-hidden="true" />
                继续编辑
              </el-button>
            </router-link>
            <el-button size="small" link type="danger" :disabled="busy" @click="remove(draft)">
              <Trash2 :size="14" style="margin-right: 3px" aria-hidden="true" />
              删除
            </el-button>
          </div>
        </article>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.draft-list {
  display: grid;
  gap: 12px;
}

.draft-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 16px;
  padding: 16px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
}

.draft-card__main {
  display: grid;
  gap: 6px;
}

.draft-card__title {
  font-size: var(--font-size-base);
  color: var(--color-text);
}
</style>
