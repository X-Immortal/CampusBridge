import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ApiError } from '@/api/http'
import { createTask, createTaskDraft, deleteTaskDraft, getTaskDraft, publishTaskDraft, updateTaskDraft } from '@/api/task'
import type { Schema } from '@/api/types'
import type { useAction } from '@/composables/useRequest'
import { draftFields, toDraftRequest } from './taskForm'

type Draft = Schema<'TaskDraftView'>

interface DraftHost {
  embeddedDraft: () => Draft | undefined
  changed: (draft?: Draft) => void
  copied: (draft: Draft) => void
}

export function useTaskDraft(host: DraftHost, { busy, run }: ReturnType<typeof useAction>) {
  const router = useRouter()
  const route = useRoute()
  const draftId = computed(() => host.embeddedDraft()?.id || Number(route.params.draftId) || undefined)
  const form = ref(draftFields())
  const editing = ref<Draft>()
  const conflict = ref(false)
  const savedSnapshot = ref('')
  const leaveDialogOpen = ref(false)
  let resolveLeave: ((leave: boolean) => void) | undefined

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

  function reset() {
    const embedded = host.embeddedDraft()
    if (embedded) return openDraft(embedded)
    editing.value = undefined
    form.value = draftFields()
    conflict.value = false
    savedSnapshot.value = ''
  }

  async function loadDraft(id: number) {
    const draft = await getTaskDraft(id)
    if (draftId.value === id) openDraft(draft)
  }

  async function reloadDraft() {
    const id = editing.value?.id
    if (!id) return
    await run(async () => {
      openDraft(await getTaskDraft(id))
      host.changed(editing.value)
    })
  }

  function handleConflict(cause: unknown): never {
    if (cause instanceof ApiError && (cause.code === 'RESOURCE_CONFLICT' || cause.status === 404)) {
      conflict.value = true
      finishLeave(false)
    }
    throw cause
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
    if (host.embeddedDraft()) host.changed(editing.value)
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
    if (host.embeddedDraft()) host.copied(saved)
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
    if (host.embeddedDraft()) host.changed()
    else {
      const back = router.options.history.state.back
      const previous = typeof back === 'string' && router.resolve(back)
      if (previous && previous.name === 'my-tasks' && previous.query.board === 'drafts') router.back()
      else await router.replace({ name: 'task-drafts' })
    }
  }

  function publish(body: Schema<'CreateTaskRequest'>) {
    const current = editing.value
    return current?.id
      ? publishTaskDraft(current.id, current.draftVersion, body).catch(handleConflict)
      : createTask(body)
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
    if (to.path !== from.path || (host.embeddedDraft() && to.fullPath !== from.fullPath)) return guardLeave()
  })

  return {
    form, editing, draftId, conflict, isDirty, markClean, reset, loadDraft, reloadDraft,
    persistDraft, saveCopy, removeDraft, publish, leaveDialogOpen, finishLeave, saveAndLeave
  }
}
