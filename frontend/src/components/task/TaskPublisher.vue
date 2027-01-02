<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { announceChange } from '@/composables/tabChanges'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import EditorHeader from '@/components/shared/EditorHeader.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Trash2 } from '@lucide/vue'
import { ApiError } from '@/api/http'
import { editTask, getTaskDetail } from '@/api/task'
import { useTaskDraft } from '@/composables/task/useTaskDraft'
import { usePointsStore } from '@/stores/points'
import type { Schema } from '@/api/types'
import { useAction, useRequest } from '@/composables/useRequest'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import { canEditTask } from '@/composables/task/taskState'
import { draftFields } from '@/composables/task/taskForm'
import LoadState from '@/components/shared/LoadState.vue'
import TaskEditor from './TaskEditor.vue'
import TaskOptions from './TaskOptions.vue'

type Draft = Schema<'TaskDraftView'>

const props = defineProps<{ draft?: Draft; refreshing?: boolean }>()
const emit = defineEmits<{ changed: [draft?: Draft]; copied: [draft: Draft] }>()
const route = useRoute()
const router = useRouter()
const action = useAction()
const { busy, run } = action
const drafts = useTaskDraft({
  embeddedDraft: () => props.draft,
  changed: draft => emit('changed', draft),
  copied: draft => emit('copied', draft)
}, action)
const { form, editing, draftId, conflict, isDirty, leaveDialogOpen, finishLeave, saveAndLeave } = drafts
const { loading, error, load } = useRequest<Schema<'SaveTaskDraftRequest'>>()
const points = usePointsStore()
const previousTaskId = computed(() => String(route.params.taskId ?? '') || undefined)
const editingTask = computed(() => route.name === 'task-edit')
const original = ref<Schema<'TaskDetailView'>>()
const { data: latest, error: refreshError, loading: refreshingTask, load: refreshTask } = useRequest<Schema<'TaskDetailView'>>()
const warning = ref<HTMLElement>()

watch(conflict, value => {
  if (value && !editingTask.value) warning.value?.scrollIntoView({ block: 'nearest' })
}, { flush: 'post' })

async function reload() {
  drafts.reset()
  original.value = undefined
  latest.value = undefined
  if (!editingTask.value) void points.reload()
  const draft = draftId.value
  const previous = previousTaskId.value
  const edit = editingTask.value
  if (props.draft) return
  await load(async () => {
    if (draft) {
      await drafts.loadDraft(draft)
      return form.value
    } else if (previous) {
      const source = await getTaskDetail(previous)
      if (previousTaskId.value !== previous || editingTask.value !== edit) return form.value
      if (source.myRole !== 'REQUESTER') throw new Error('只有发布人可以修改或复制任务。')
      if (edit) {
        if (!canEditTask(source) || !source.termsVersion) throw new Error('仅招募中且没有有效申请时可以编辑任务。')
        original.value = source
      } else if (!['REJECTED', 'COMPLETED', 'CANCELLED'].includes(source.status ?? '')) {
        throw new Error('任务结束后可以再发类似任务。')
      }
      form.value = draftFields(source, !edit)
    }
    drafts.markClean()
    return form.value
  })
}

async function loadLatest() {
  try {
    await ElMessageBox.confirm('本页未保存的修改将丢失。', '使用最新版本', { confirmButtonText: '放弃本页修改并更新' })
  } catch {
    return
  }
  if (editing.value?.id) await drafts.reloadDraft()
  else await reload()
}

function checkLatestTask() {
  const id = original.value?.id
  if (id) return refreshTask(() => getTaskDetail(id))
}

async function updateTerms(body: Schema<'CreateTaskRequest'>) {
  const { id, termsVersion } = original.value ?? {}
  if (!id || !termsVersion || conflict.value) return
  try {
    return await editTask(id, { ...body, termsVersion })
  } catch (cause) {
    if (cause instanceof ApiError && (cause.status === 409 || cause.status === 403)) {
      conflict.value = true
      await checkLatestTask()
    }
    throw cause
  }
}

async function publish(body: Schema<'CreateTaskRequest'>) {
  let taskId: string | undefined
  const ok = await run(async () => {
    const task = editingTask.value ? await updateTerms(body) : await drafts.publish(body)
    taskId = task?.id
  })
  if (!ok || !taskId) return
  announceChange({ kind: 'task', taskId, action: 'published' })
  drafts.markClean()
  const back = router.options.history.state.back
  const destination = { name: 'task-detail', params: { taskId } }
  if (editingTask.value && typeof back === 'string' && isCollaborationLocation(router.resolve(back), taskId)) {
    router.back()
  } else if (props.draft) {
    await router.push(destination)
  } else {
    await router.replace(destination)
  }
}

watch([draftId, previousTaskId, editingTask], reload, { immediate: true })
</script>

<template>
  <div :class="{ embedded: draft }">
    <EditorHeader
      :title="editingTask ? '编辑任务' : draftId ? '编辑草稿' : previousTaskId ? '再发类似任务' : '发布任务'"
      :fallback="draft ? undefined : draftId ? { name: 'my-tasks', query: { tab: 'drafts' } } : { name: 'discovery', query: { tab: 'tasks' } }"
    >
      <span v-if="editing && isDirty" class="unsaved">未保存</span>
      <AskAgent v-if="editing?.id" :label="editing.title" :reference="{ type: 'draft', draftId: editing.id, draftVersion: editing.draftVersion }"
        :preserve-editor="isDirty" />
      <TaskOptions v-if="editing" label="更多草稿操作">
        <el-dropdown-item :icon="Trash2" :disabled="busy || refreshing || conflict" @click="drafts.removeDraft">删除草稿</el-dropdown-item>
      </TaskOptions>
    </EditorHeader>
    <LoadState skeleton="form" :loading="loading" :error="error" @retry="reload">
      <div v-if="conflict" ref="warning" class="conflict">
        <StatusBanner v-if="editingTask" tone="warning" text="任务已变化，本页输入已保留。请核对最新任务后重新编辑。">
          <p v-if="latest">{{ latest.title }} · {{ canEditTask(latest) ? '仍可编辑' : '当前无法编辑' }}</p>
          <p v-if="refreshError">{{ refreshError }}</p>
          <div class="actions">
            <BrowseLink class="action-link" :to="{ name: 'task-detail', params: { taskId: previousTaskId } }">查看最新任务</BrowseLink>
            <el-button v-if="refreshError" :loading="refreshingTask" @click="checkLatestTask">重试</el-button>
            <el-button v-if="latest && canEditTask(latest)" :disabled="busy" @click="loadLatest">使用最新版本</el-button>
            <el-button :disabled="busy" @click="drafts.saveCopy">另存为新草稿</el-button>
          </div>
        </StatusBanner>
        <StatusBanner v-else tone="warning" text="草稿已在其他页面更新或删除，本页输入已保留。">
          <div class="actions">
            <el-button :disabled="busy" @click="drafts.saveCopy">另存为新草稿</el-button>
            <el-button :disabled="busy" @click="loadLatest">使用最新版本</el-button>
          </div>
        </StatusBanner>
      </div>
      <TaskEditor
        v-model="form"
        :key="editing?.id"
        :embedded="!!draft"
        :busy="busy || refreshing"
        :available-points="editingTask ? undefined : points.account?.balance"
        :original="original"
        :conflict="conflict"
        @save="drafts.persistDraft"
        @publish="publish"
      />
    </LoadState>

    <el-dialog
      v-model="leaveDialogOpen"
      append-to-body
      :title="editingTask ? '离开前另存为草稿？' : '离开前保存草稿？'"
      width="min(92vw, 440px)"
      :close-on-click-modal="false"
      :close-on-press-escape="!busy"
      :show-close="!busy"
      @close="finishLeave(false)"
    >
      <template #footer>
        <div class="actions leave-actions">
          <el-button :disabled="busy" @click="finishLeave(false)">继续编辑</el-button>
          <el-button :disabled="busy" @click="finishLeave(true)">放弃修改</el-button>
          <el-button v-if="!conflict" type="primary" :loading="busy" @click="saveAndLeave">保存并离开</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.unsaved { color: var(--color-warning-text); }
.leave-actions { justify-content: flex-end; }
.conflict { margin: 16px var(--editor-pad, 0); }
.embedded { display: flex; flex-direction: column; flex: 1 0 auto; }
</style>
