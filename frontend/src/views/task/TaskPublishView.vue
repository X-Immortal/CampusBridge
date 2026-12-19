<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter, type RouteLocationNormalized } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ApiError } from '@/api/http'
import BackLink from '@/components/shared/BackLink.vue'
import { FileWarning, Save, ShieldCheck } from '@lucide/vue'
import {
  createTask, editTask, createTaskDraft, getTaskDetail, getTaskDraft, publishTaskDraft, updateTaskDraft
} from '@/api/task'
import { getPointAccount } from '@/api/account'
import type { Result, Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import { canEditTask } from '@/composables/task/taskState'
import { draftFields, toDraftRequest } from '@/composables/task/taskForm'
import LoadState from '@/components/shared/LoadState.vue'
import TaskEditor from '@/components/task/TaskEditor.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const { busy, run } = useAction()
const { loading, error, load } = useRequest<Schema<'SaveTaskDraftRequest'>>()
const { data: points, load: loadPoints } = useRequest<Result<'account'>>()
const form = ref(draftFields())
const draftId = computed(() => Number(route.params.draftId) || undefined)
const previousTaskId = computed(() => Number(route.params.taskId) || undefined)
const editingTask = computed(() => route.name === 'task-edit')
const original = ref<Schema<'TaskDetailView'>>()
const { data: latest, error: refreshError, loading: refreshing, load: refreshTask } = useRequest<Schema<'TaskDetailView'>>()
const verified = computed(() => session.identity?.verified)

const editing = ref<{ id: number; version: number }>()
const conflict = ref(false)
const savedSnapshot = ref('')
const leaveDialogOpen = ref(false)
const pendingTarget = ref<RouteLocationNormalized | null>(null)
const bypassGuard = ref(false)

function serializeForm() {
  return JSON.stringify(toDraftRequest(form.value))
}

function markClean() {
  savedSnapshot.value = serializeForm()
}

const isDirty = computed(() => Boolean(verified.value) && savedSnapshot.value !== '' && serializeForm() !== savedSnapshot.value)

async function reload() {
  editing.value = undefined
  original.value = undefined
  latest.value = undefined
  conflict.value = false
  form.value = draftFields()
  savedSnapshot.value = ''
  if (!verified.value) return
  if (!editingTask.value) void loadPoints(getPointAccount)
  const draft = draftId.value
  const previous = previousTaskId.value
  const edit = editingTask.value
  const viewer = session.identity?.id
  await load(async () => {
    if (draft) {
      const source = await getTaskDraft(draft)
      if (draftId.value !== draft || viewer !== session.identity?.id) return form.value
      editing.value = { id: draft, version: source.draftVersion }
      form.value = draftFields(source)
    } else if (previous) {
      const source = await getTaskDetail(previous)
      if (previousTaskId.value !== previous || editingTask.value !== edit || viewer !== session.identity?.id) return form.value
      if (source.myRole !== 'REQUESTER') throw new Error('仅发布者可修改或复制该任务。')
      if (edit) {
        if (!canEditTask(source) || !source.termsVersion) throw new Error('仅招募中且没有有效申请时可以编辑任务。')
        original.value = source
      } else if (!['REJECTED', 'COMPLETED', 'CANCELLED'].includes(source.status ?? '')) {
        throw new Error('任务结束后可复制需求另发。')
      }
      form.value = draftFields(source, !edit)
    }
    markClean()
    return form.value
  })
}

function handleConflict(cause: unknown): never {
  if (cause instanceof ApiError && cause.status === 409 && cause.code === 'RESOURCE_CONFLICT') {
    conflict.value = true
    cancelLeave()
  }
  throw cause
}

async function loadLatest() {
  try {
    await ElMessageBox.confirm('加载后会替换本页的编辑内容。', editingTask.value ? '加载最新约定' : '加载最新草稿', { confirmButtonText: '替换并加载' })
  } catch {
    return
  }
  await reload()
}

async function persistDraft(body: Schema<'SaveTaskDraftRequest'>, navigateToEdit = true) {
  const current = editing.value
  let savedId = current?.id
  const ok = await run(async () => {
    const draft = current
      ? await updateTaskDraft(current.id, current.version, body).catch(handleConflict)
      : await createTaskDraft(body)
    if (current) current.version = draft.draftVersion
    savedId = draft.id ?? savedId
  }, '草稿已保存')
  if (!ok) return false
  markClean()
  if (navigateToEdit && !draftId.value && savedId) {
    bypassGuard.value = true
    await router.replace({ name: 'task-draft-edit', params: { draftId: savedId } })
  }
  return true
}

async function saveCopy() {
  await run(async () => {
    const draft = await createTaskDraft(toDraftRequest(form.value))
    markClean()
    bypassGuard.value = true
    await router.replace({ name: 'task-draft-edit', params: { draftId: draft.id } })
  }, '已另存为新草稿')
}

async function save(body: Schema<'SaveTaskDraftRequest'>) {
  await persistDraft(body, true)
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
  await run(async () => {
    const current = editing.value
    const task = editingTask.value
      ? await updateTerms(body)
      : current
        ? await publishTaskDraft(current.id, current.version, body).catch(handleConflict)
        : await createTask(body)
    if (!task) return
    markClean()
    bypassGuard.value = true
    const back = router.options.history.state.back
    if (editingTask.value && typeof back === 'string' && isCollaborationLocation(router.resolve(back), task.id)) {
      router.back()
    } else {
      await router.replace(task.id ? { name: 'task-detail', params: { taskId: task.id } } : { name: 'my-tasks' })
    }
  })
}

function cancelLeave() {
  leaveDialogOpen.value = false
  pendingTarget.value = null
}

async function discardAndLeave() {
  const target = pendingTarget.value
  leaveDialogOpen.value = false
  pendingTarget.value = null
  if (!target) return
  bypassGuard.value = true
  await router.push(target.fullPath)
}

async function saveAndLeave() {
  const target = pendingTarget.value
  const ok = await persistDraft(toDraftRequest(form.value), false)
  if (!ok) return
  leaveDialogOpen.value = false
  pendingTarget.value = null
  if (!target) return
  bypassGuard.value = true
  await router.push(target.fullPath)
}

function beforeUnload(event: BeforeUnloadEvent) {
  if (isDirty.value || busy.value) { event.preventDefault(); event.returnValue = '' }
}
onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))

function guardLeave(to: RouteLocationNormalized) {
  if (bypassGuard.value) {
    bypassGuard.value = false
    return true
  }
  if (busy.value) return false
  if (!isDirty.value) return true
  pendingTarget.value = to
  leaveDialogOpen.value = true
  return false
}
onBeforeRouteLeave(guardLeave)
onBeforeRouteUpdate((to, from) => to.path === from.path ? true : guardLeave(to))

watch([draftId, previousTaskId, editingTask, verified, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="发布导航">
      <BackLink :fallback="{ name: 'home', query: { view: 'tasks' } }" label="找任务" />
      <router-link class="crumb-link" :to="{ name: 'task-drafts' }">我的草稿箱</router-link>
    </nav>

    <article v-if="!verified" class="paper-surface verify-gate">
      <div class="verify-gate__body">
        <ShieldCheck :size="24" class="verify-gate__icon" aria-hidden="true" />
        <div class="verify-gate__copy">
          <strong>完成校园实名认证后即可发布任务</strong>
        </div>
        <router-link :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }">
          <el-button type="primary">前往实名认证</el-button>
        </router-link>
      </div>
    </article>

    <LoadState v-else :loading="loading" :error="error" @retry="reload">
      <div class="publish-layout">
        <article class="paper-surface publish-card">
          <header class="publish-card__head">
            <h1 class="section-title">{{ editingTask ? '编辑招募中的任务' : draftId ? '编辑任务草稿' : previousTaskId ? '再来一单' : '发布互助任务' }}</h1>
            <span v-if="isDirty" class="cb-badge cb-badge--warning">有未保存的更改</span>
          </header>
          <div class="publish-card__body">
            <el-alert v-if="conflict && editingTask" type="warning" :closable="false" title="任务已变化，本页输入已保留。请核对最新任务后重新编辑。">
              <p v-if="latest">{{ latest.title }} · {{ canEditTask(latest) ? '仍可编辑' : '当前无法编辑' }}</p>
              <p v-if="refreshError">{{ refreshError }}</p>
              <div class="actions">
                <router-link class="action-link" :to="{ name: 'task-detail', params: { taskId: previousTaskId } }" target="_blank">查看最新任务</router-link>
                <el-button v-if="refreshError" :loading="refreshing" @click="checkLatestTask">重试</el-button>
                <el-button v-if="latest && canEditTask(latest)" :disabled="busy" @click="loadLatest">加载最新约定</el-button>
                <el-button :disabled="busy" @click="saveCopy">另存为新草稿</el-button>
              </div>
            </el-alert>
            <el-alert v-else-if="conflict" type="warning" :closable="false" title="其他页面已保存新版本，本页内容已保留">
              <div class="actions">
                <el-button :disabled="busy" @click="saveCopy">另存为新草稿</el-button>
                <el-button :disabled="busy" @click="loadLatest">加载最新草稿</el-button>
              </div>
            </el-alert>
            <TaskEditor
              v-model="form"
              :busy="busy"
              :available-points="editingTask ? undefined : points?.balance"
              :original="original"
              :conflict="conflict"
              @save="save"
              @publish="publish"
            />
          </div>
        </article>


      </div>
    </LoadState>

    <el-dialog
      v-model="leaveDialogOpen"
      append-to-body
      title="离开前是否保存草稿？"
      width="min(92vw, 440px)"
      :close-on-click-modal="!busy"
      @close="pendingTarget = null"
    >
      <div class="leave-guard">
        <div class="leave-guard__icon" aria-hidden="true">
          <FileWarning :size="20" />
        </div>
        <div class="leave-guard__copy">
          <strong>当前修改尚未保存</strong>
          <p class="muted">离开前是否保存为草稿？</p>
        </div>
      </div>

      <template #footer>
        <div class="leave-guard__actions">
          <el-button :disabled="busy" @click="cancelLeave">继续编辑</el-button>
          <el-button type="danger" plain :disabled="busy" @click="discardAndLeave">不保存离开</el-button>
          <el-button type="primary" :loading="busy" @click="saveAndLeave">
            <Save :size="14" style="margin-right: 5px" aria-hidden="true" />
            保存草稿并离开
          </el-button>
        </div>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.publish-layout { width: min(100%, 860px); margin-inline: auto; }

.verify-gate {
  padding: 22px 24px;
}

.verify-gate__body {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.verify-gate__icon {
  color: var(--color-brand);
  flex-shrink: 0;
}

.verify-gate__copy {
  flex: 1;
  display: grid;
  gap: 4px;
}

.verify-gate__copy p {
  margin: 0;
}

.publish-card__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 20px clamp(18px, 3vw, 28px) 16px;
  border-bottom: 1px solid var(--color-border-soft);
}

.publish-card__body {
  padding: 22px clamp(18px, 3vw, 28px) 28px;
}

.leave-guard {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.leave-guard__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-control);
  background: var(--color-warning-bg);
  color: var(--color-warning-text);
  flex-shrink: 0;
}

.leave-guard__copy {
  display: grid;
  gap: 6px;
}

.leave-guard__copy strong {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.leave-guard__copy p {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
}

.leave-guard__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}
</style>
