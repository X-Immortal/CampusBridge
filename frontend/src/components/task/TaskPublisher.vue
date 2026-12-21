<script setup lang="ts">
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { announceChange, refreshOnChange } from '@/composables/tabChanges'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import EditorHeader from '@/components/shared/EditorHeader.vue'
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Trash2 } from '@lucide/vue'
import { ApiError } from '@/api/http'
import {
  createTask, editTask, createTaskDraft, deleteTaskDraft, getTaskDetail, getTaskDraft, publishTaskDraft, updateTaskDraft
} from '@/api/task'
import { getPointAccount } from '@/api/account'
import type { Result, Schema } from '@/api/types'
import { useAction, useRequest } from '@/composables/useRequest'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import { canEditTask } from '@/composables/task/taskState'
import { draftFields, toDraftRequest } from '@/composables/task/taskForm'
import LoadState from '@/components/shared/LoadState.vue'
import TaskEditor from './TaskEditor.vue'
import TaskOptions from './TaskOptions.vue'

type Draft = Schema<'TaskDraftView'>

const props = defineProps<{ draft?: Draft; refreshing?: boolean }>()
const emit = defineEmits<{ changed: [draft?: Draft]; copied: [draft: Draft] }>()
const route = useRoute()
const router = useRouter()
const { busy, run } = useAction()
const { loading, error, load } = useRequest<Schema<'SaveTaskDraftRequest'>>()
const { data: points, load: loadPoints } = useRequest<Result<'account'>>()
const form = ref(draftFields())
const draftId = computed(() => props.draft?.id || Number(route.params.draftId) || undefined)
const previousTaskId = computed(() => Number(route.params.taskId) || undefined)
const editingTask = computed(() => route.name === 'task-edit')
const original = ref<Schema<'TaskDetailView'>>()
const { data: latest, error: refreshError, loading: refreshingTask, load: refreshTask } = useRequest<Schema<'TaskDetailView'>>()
const editing = ref<Draft>()
const conflict = ref(false)
const savedSnapshot = ref('')
const leaveDialogOpen = ref(false)
let resolveLeave: ((leave: boolean) => void) | undefined
const warning = ref<HTMLElement>()

refreshOnChange(change => change.kind === 'check-in' || (change.kind === 'task' && change.action !== 'reviewed'), () => {
  if (!editingTask.value) void loadPoints(getPointAccount)
})

function serializeForm() {
  return JSON.stringify(toDraftRequest(form.value))
}

function markClean() {
  savedSnapshot.value = serializeForm()
}

const isDirty = computed(() => savedSnapshot.value !== '' && serializeForm() !== savedSnapshot.value)

function openDraft(draft: Draft) {
  editing.value = draft
  form.value = draftFields(draft)
  conflict.value = false
  markClean()
}

async function reload() {
  editing.value = undefined
  original.value = undefined
  latest.value = undefined
  conflict.value = false
  form.value = draftFields()
  savedSnapshot.value = ''
  if (!editingTask.value) void loadPoints(getPointAccount)
  const draft = draftId.value
  const previous = previousTaskId.value
  const edit = editingTask.value
  if (props.draft) {
    openDraft(props.draft)
    return
  }
  await load(async () => {
    if (draft) {
      const source = await getTaskDraft(draft)
      if (draftId.value !== draft) return form.value
      openDraft(source)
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
    markClean()
    return form.value
  })
}

function handleConflict(cause: unknown): never {
  if (cause instanceof ApiError && (cause.code === 'RESOURCE_CONFLICT' || cause.status === 404)) {
    conflict.value = true
    finishLeave(false)
    void nextTick(() => warning.value?.scrollIntoView({ block: 'nearest' }))
  }
  throw cause
}

async function loadLatest() {
  try {
    await ElMessageBox.confirm('本页未保存的修改将丢失。', '使用最新版本', { confirmButtonText: '放弃本页修改并更新' })
  } catch {
    return
  }
  const id = editing.value?.id
  if (!id) return reload()
  await run(async () => {
    openDraft(await getTaskDraft(id))
    emit('changed', editing.value)
  })
}

async function persistDraft(body: Schema<'SaveTaskDraftRequest'>, leaving = false) {
  const current = editing.value
  const ok = await run(async () => {
    const saved = current?.id
      ? await updateTaskDraft(current.id, current.draftVersion, body).catch(handleConflict)
      : await createTaskDraft(body)
    openDraft(saved)
  }, '草稿已保存')
  if (!ok) return false
  if (props.draft) emit('changed', editing.value)
  else if (!leaving && !current && editing.value?.id) {
    await router.replace({ name: 'task-draft-edit', params: { draftId: editing.value.id } })
  }
  return true
}

async function saveCopy() {
  const ok = await run(async () => {
    openDraft(await createTaskDraft(toDraftRequest(form.value)))
  }, '已另存为新草稿')
  const saved = editing.value
  if (!ok || !saved?.id) return
  if (props.draft) emit('copied', saved)
  else await router.replace({ name: 'task-draft-edit', params: { draftId: saved.id } })
}

async function removeDraft() {
  const { id, draftVersion } = editing.value ?? {}
  if (!id || !draftVersion) return
  try {
    await ElMessageBox.confirm(isDirty.value ? '这份草稿和未保存的修改将一起删除，删除后无法恢复。' : '删除后无法恢复这份草稿。', '删除草稿', {
      type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (!await run(() => deleteTaskDraft(id, draftVersion).catch(handleConflict), '草稿已删除')) return
  markClean()
  if (props.draft) emit('changed')
  else {
    const back = router.options.history.state.back
    const previous = typeof back === 'string' && router.resolve(back)
    if (previous && previous.name === 'my-tasks' && previous.query.board === 'drafts') router.back()
    else await router.replace({ name: 'task-drafts' })
  }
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
  let taskId: number | undefined
  const ok = await run(async () => {
    const current = editing.value
    const task = editingTask.value
      ? await updateTerms(body)
      : current?.id
        ? await publishTaskDraft(current.id, current.draftVersion, body).catch(handleConflict)
        : await createTask(body)
    taskId = task?.id
  })
  if (!ok || !taskId) return
  announceChange({ kind: 'task', taskId, action: 'published' })
  markClean()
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

function finishLeave(leave: boolean) {
  resolveLeave?.(leave)
  resolveLeave = undefined
  leaveDialogOpen.value = false
}

async function saveAndLeave() {
  if (await persistDraft(toDraftRequest(form.value), true)) finishLeave(true)
}

function beforeUnload(event: BeforeUnloadEvent) {
  if (isDirty.value || busy.value) { event.preventDefault(); event.returnValue = '' }
}
onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))

function guardLeave() {
  if (busy.value || resolveLeave) return false
  if (!isDirty.value) return true
  leaveDialogOpen.value = true
  // 让原导航继续，保留浏览器后退和列表内替换地址的语义。
  return new Promise<boolean>(resolve => { resolveLeave = resolve })
}

onBeforeRouteLeave(guardLeave)
onBeforeRouteUpdate((to, from) => {
  if (to.path !== from.path || (props.draft && to.fullPath !== from.fullPath)) return guardLeave()
})

watch([draftId, previousTaskId, editingTask], reload, { immediate: true })
</script>

<template>
  <div :class="{ embedded: draft }">
    <EditorHeader
      :title="editingTask ? '编辑任务' : draftId ? '编辑草稿' : previousTaskId ? '再发类似任务' : '发布任务'"
      :fallback="draft ? undefined : draftId ? { name: 'task-drafts' } : { name: 'home', query: { view: 'tasks' } }"
    >
      <span v-if="editing && isDirty" class="unsaved">未保存</span>
      <TaskOptions v-if="editing" label="更多草稿操作">
        <el-dropdown-item :icon="Trash2" :disabled="busy || refreshing || conflict" @click="removeDraft">删除草稿</el-dropdown-item>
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
            <el-button :disabled="busy" @click="saveCopy">另存为新草稿</el-button>
          </div>
        </StatusBanner>
        <StatusBanner v-else tone="warning" text="草稿已在其他页面更新或删除，本页输入已保留。">
          <div class="actions">
            <el-button :disabled="busy" @click="saveCopy">另存为新草稿</el-button>
            <el-button :disabled="busy" @click="loadLatest">使用最新版本</el-button>
          </div>
        </StatusBanner>
      </div>
      <TaskEditor
        v-model="form"
        :key="editing?.id"
        :embedded="!!draft"
        :busy="busy || refreshing"
        :available-points="editingTask ? undefined : points?.balance"
        :original="original"
        :conflict="conflict"
        @save="persistDraft"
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
