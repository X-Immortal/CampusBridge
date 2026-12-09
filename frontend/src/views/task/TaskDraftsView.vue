<script setup lang="ts">
import { watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { Clock3, FileEdit, Trash2 } from '@lucide/vue'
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
  <WorkspaceTaskNav>
    <header class="ws-head">
      <div class="ws-head__title">
        <h1 class="section-title">草稿箱</h1>
        <span v-if="data" class="ws-count tabular">{{ data.length }}</span>
      </div>
    </header>

    <section v-if="!session.identity?.verified" class="paper-surface verify-prompt">
      <span>完成校园实名认证后可保存和发布任务草稿。</span>
      <router-link :to="{ name: 'account', query: { section: 'verification' } }">
        <el-button type="primary" size="small">前往实名认证</el-button>
      </router-link>
    </section>

    <LoadState v-else :loading="loading" :error="error" :empty="!data?.length" empty-text="当前没有保存的任务草稿" @retry="reload">
      <div class="draft-grid">
        <article v-for="draft in data" :key="draft.id" class="paper-surface draft-card">
          <div class="draft-card__top">
            <span v-if="draft.category" class="cb-badge cb-badge--neutral">{{ taskCategories[draft.category] }}</span>
            <span v-else class="cb-badge cb-badge--neutral">未选品类</span>
            <span class="draft-card__time tabular">
              <Clock3 :size="12" aria-hidden="true" />
              {{ formatDateTime(draft.updatedAt) }}
            </span>
          </div>

          <h2 class="draft-card__title">{{ draft.title || '未命名草稿' }}</h2>

          <footer class="draft-card__foot">
            <router-link :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }" class="quiet-control draft-edit-btn">
              <FileEdit :size="13" aria-hidden="true" />
              继续编辑
            </router-link>
            <el-button size="small" link type="danger" :disabled="busy" @click="remove(draft)">
              <Trash2 :size="13" style="margin-right: 3px" aria-hidden="true" />
              删除
            </el-button>
          </footer>
        </article>
      </div>
    </LoadState>
  </WorkspaceTaskNav>
</template>

<style scoped>
.ws-head__title {
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
}

.ws-count {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.verify-prompt {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.draft-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.draft-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 18px 14px;
}

.draft-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.draft-card__time {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.draft-card__title {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.draft-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 4px;
}

.draft-edit-btn {
  min-height: 30px;
  padding: 4px 12px;
  font-size: var(--font-size-xs);
}

@media (max-width: 720px) {
  .draft-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
