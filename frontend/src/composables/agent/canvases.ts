import { shallowReactive } from 'vue'
import { getCanvas, saveCanvas, type AgentSchema, type Canvas } from '@/api/agent'
import { announceChange } from '@/composables/tabChanges'
import { useAction } from '@/composables/useRequest'
import { ApiError } from '@/api/http'
import { createSurface, type Surface, type SurfaceFrame } from './surface'

type Entry = AgentSchema<'CanvasEntry'>
type Editor = {
  id: string
  revision: number
  surface?: Surface
  dirty: boolean
  saving?: Promise<void>
  conflict?: Canvas
  error: string
  timer?: ReturnType<typeof setTimeout>
}

export function createCanvases(threadId: string, submit: (action: AgentSchema<'UserAction'>) => void, refresh: () => Promise<void>) {
  const directory = shallowReactive(new Map<string, Entry>())
  const panel = shallowReactive({ editor: undefined as Editor | undefined, expanded: false })
  const { run, busy: switching } = useAction()
  const announce = () => announceChange({ kind: 'agent', threadId })
  let attached = true
  let syncPending = false

  function remember({ surfaceId, title, summary, revision }: Entry) {
    directory.set(surfaceId, { surfaceId, title, summary, revision })
  }

  function release() {
    const editor = panel.editor
    panel.editor = undefined
    clearTimeout(editor?.timer)
    editor?.surface?.dispose()
  }

  function loadEditor(snapshot: Canvas | null) {
    release()
    if (!snapshot || !attached) return
    remember(snapshot)
    const { surfaceId: id, revision, operations } = snapshot
    const editor = shallowReactive<Editor>({ id, revision, dirty: false, error: '' })
    panel.editor = editor
    try {
      const surface = createSurface(id, operations, submit)
      editor.surface = surface
      surface.model.dataModel.subscribe('', () => {
        if (panel.editor !== editor) return
        editor.dirty = true
        clearTimeout(editor.timer)
        editor.timer = setTimeout(() => { void flush() }, 600)
      })
    } catch {
      editor.error = '编辑区加载失败，请刷新会话'
    }
  }

  function restore(entries: Entry[], active: Canvas | null) {
    if (!attached) return
    const initial = !directory.size
    directory.clear()
    for (const entry of entries) remember(entry)
    const editor = panel.editor
    if (editor && editor.id === active?.surfaceId) {
      if (editor.revision > active.revision || (editor.revision === active.revision && editor.surface)) return
      if (editor.dirty && !editor.saving) {
        editor.conflict = active
        panel.expanded = true
        return
      }
    }
    if (editor && (editor.dirty || editor.saving)) {
      // Re-read the selection after saving instead of retaining another window's snapshot.
      syncPending = true
      if (editor.conflict || editor.error) panel.expanded = true
      else void run(flush)
      return
    }
    loadEditor(active)
    if (initial && active) panel.expanded = true
  }

  async function update(frame: Extract<SurfaceFrame, { presentation: 'canvas' }>) {
    if (!attached) return
    const { surfaceId, title, summary, revision, open, baseRevision, a2ui_operations: operations } = frame
    const previous = directory.get(surfaceId)
    if (previous && previous.revision > revision) return
    remember(frame)
    if (!open) return
    const editor = panel.editor
    if (operations.some(op => 'createSurface' in op)) {
      if (editor?.id !== surfaceId || editor.revision !== revision || !editor.surface) {
        loadEditor({ surfaceId, title, summary, revision, open, operations })
      }
      panel.expanded = true
      return
    }
    if (editor?.id === surfaceId && editor.surface) {
      if (revision <= editor.revision) return
      if (editor.revision === baseRevision) {
        try {
          if (operations.length) editor.surface.apply(operations)
          editor.revision = revision
          return
        } catch {
          // Recover from the persisted snapshot below.
        } finally {
          // SDK data subscriptions also fire for committed server updates.
          clearTimeout(editor.timer)
          editor.dirty = false
        }
      }
    }
    const snapshot = await getCanvas(threadId, surfaceId)
    if (attached && snapshot.open && panel.editor === editor) loadEditor(snapshot)
  }

  async function persist(editor: Editor, surface: Surface) {
    editor.dirty = false
    editor.error = ''
    try {
      const saved = await saveCanvas(threadId, editor.id, { revision: editor.revision, data: surface.data() })
      editor.revision = saved.revision
      remember(saved)
      announce()
    } catch (error) {
      editor.dirty = true
      editor.error = '保存失败，请重试'
      panel.expanded = true
      if (error instanceof ApiError && error.status === 409 && attached) {
        const latest = await getCanvas(threadId, editor.id)
        if (latest.revision !== editor.revision) editor.conflict = latest
        syncPending = true
      }
      throw error
    }
  }

  async function flush() {
    const editor = panel.editor
    if (!editor) return true
    while (editor.dirty || editor.saving) {
      clearTimeout(editor.timer)
      if (!editor.saving) {
        if (!editor.surface || editor.conflict) {
          panel.expanded = true
          return false
        }
        editor.saving = persist(editor, editor.surface).finally(() => { editor.saving = undefined })
      }
      try {
        await editor.saving
      } catch {
        // 保存失败或版本冲突由编辑区展示，调用方只需中止当前操作。
        return false
      }
    }
    if (syncPending && attached) {
      syncPending = false
      await refresh()
    }
    return true
  }

  async function switchCanvas(id: string | null) {
    if (id === panel.editor?.id) {
      panel.expanded = true
      return
    }
    await run(async () => {
      const current = panel.editor
      if (!await flush()) return
      if (!attached || panel.editor !== current) return
      const surfaceId = id ?? current?.id
      if (!surfaceId) return
      const revision = id === null ? current?.revision : directory.get(id)?.revision
      if (!revision) return
      try {
        const saved = await saveCanvas(threadId, surfaceId, { revision, open: id !== null })
        announce()
        if (!attached) return
        if ('operations' in saved) loadEditor(saved)
        else {
          remember(saved)
          release()
        }
        if (id) panel.expanded = true
      } catch (error) {
        if (error instanceof ApiError && error.status === 409) await refresh()
        throw error
      }
    })
  }

  function resolve(keepLocal: boolean) {
    const editor = panel.editor
    if (!editor?.conflict) return
    const local = keepLocal ? editor.surface?.data() : undefined
    loadEditor(editor.conflict)
    if (local) panel.editor?.surface?.model.dataModel.set('', local)
    void run(flush)
  }

  function context() {
    const item = panel.editor
    if (!item) return {}
    if (!item.surface || item.conflict || item.dirty || item.saving) throw new Error('请先保存编辑区')
    return {
      a2uiClientDataModel: { version: 'v0.9.1' as const, surfaces: { [item.id]: item.surface.data() } },
      canvasRevisions: { [item.id]: item.revision }
    }
  }

  function dispose() {
    attached = false
    syncPending = false
    release()
    directory.clear()
  }

  return {
    directory, panel, restore, update, switchCanvas, resolve, flush, context, dispose,
    attach() { attached = true },
    get switching() { return switching.value },
    get unsaved() { return !!(panel.editor?.dirty || panel.editor?.saving) }
  }
}

export type Canvases = ReturnType<typeof createCanvases>
