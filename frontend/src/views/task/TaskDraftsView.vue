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
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <h1 class="section-title">工作台</h1>
      <router-link v-if="session.identity?.verified" :to="{ name: 'task-publish' }">
        <el-button type="primary" size="small">
          <Plus :size="14" style="margin-right: 4px" aria-hidden="true" />
          新建任务
        </el-button>
      </router-link>
    </div>

    <WorkspaceTaskNav />

    <section v-if="!session.identity?.verified" class="paper-list">
      <div class="paper-list__row actions">
        <span>完成校园实名认证后可保存和发布任务草稿。</span>
        <router-link :to="{ name: 'account', query: { section: 'verification' } }">
          <el-button type="primary" size="small">前往实名认证</el-button>
        </router-link>
      </div>
    </section>

    <section v-else class="paper-list">
      <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="当前没有保存的任务草稿" @retry="reload">
        <article v-for="draft in data" :key="draft.id" class="paper-list__row draft-row">
          <div class="draft-row__main">
            <strong class="draft-row__title">{{ draft.title || '未命名草稿' }}</strong>
            <div class="draft-row__meta tabular">
              <span v-if="draft.category">{{ taskCategories[draft.category] }}</span>
              <span v-if="draft.category" class="meta-sep">·</span>
              <span>更新于 {{ formatDateTime(draft.updatedAt) }}</span>
            </div>
          </div>
          <div class="actions">
            <router-link :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }">
              <el-button size="small">
                <FileEdit :size="13" style="margin-right: 4px" aria-hidden="true" />
                继续编辑
              </el-button>
            </router-link>
            <el-button size="small" link type="danger" :disabled="busy" @click="remove(draft)">
              <Trash2 :size="13" style="margin-right: 3px" aria-hidden="true" />
              删除
            </el-button>
          </div>
        </article>
      </LoadState>
    </section>
  </section>
</template>

<style scoped>
.draft-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.draft-row__main {
  display: grid;
  gap: 4px;
}

.draft-row__title {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.draft-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-sep {
  opacity: 0.55;
}
</style>
