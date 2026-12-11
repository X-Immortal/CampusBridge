<script setup lang="ts">
import { watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { FileEdit, Trash2 } from '@lucide/vue'
import { deleteTaskDraft, listTaskDrafts } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { taskCategories } from '@/constants/task'
import LoadState from '@/components/shared/LoadState.vue'
import MyShell from '@/components/account/MyShell.vue'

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
  <MyShell>
    <header class="mine-head">
      <h1 class="mine-head__title">草稿箱</h1>
    </header>

    <section v-if="!session.identity?.verified" class="paper-surface verify-prompt">
      <span>完成校园实名认证后可保存和发布任务草稿。</span>
      <router-link :to="{ name: 'account', query: { section: 'verification' } }">
        <el-button type="primary" size="small">前往实名认证</el-button>
      </router-link>
    </section>

    <LoadState v-else :loading="loading" :error="error" :empty="!data?.length" empty-text="还没有草稿，写不完的需求可以先存起来" @retry="reload">
      <div class="paper-list">
        <article v-for="draft in data" :key="draft.id" class="paper-list__row mine-row">
          <div class="mine-row__main">
            <h2 class="mine-row__title">
              <router-link class="card-link" :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }">
                {{ draft.title || '未命名草稿' }}
              </router-link>
            </h2>
            <p class="mine-row__meta">
              <span>{{ draft.category ? taskCategories[draft.category] : '未选品类' }}</span>
              <span v-if="draft.campus">{{ draft.campus }}</span>
              <span v-if="draft.updatedAt">更新于 {{ formatRelativeTime(draft.updatedAt) }}</span>
            </p>
          </div>

          <div class="mine-row__actions">
            <router-link :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }" class="action-link card-control">
              <FileEdit :size="13" aria-hidden="true" />继续编辑
            </router-link>
            <el-button size="small" link type="danger" :disabled="busy" @click="remove(draft)">
              <Trash2 :size="13" style="margin-right: 3px" aria-hidden="true" />删除
            </el-button>
          </div>
        </article>
      </div>
    </LoadState>
  </MyShell>
</template>

<style scoped>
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
</style>
