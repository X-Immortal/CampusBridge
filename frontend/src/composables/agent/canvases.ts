import { reactive, shallowReactive } from 'vue'
import { getCanvas, saveCanvas, type AgentSchema, type Canvas } from '@/api/agent'
import { announceChange } from '@/composables/tabChanges'
import { useAction } from '@/composables/useRequest'
import { ApiError } from '@/api/http'
import { createSurface, type Surface, type SurfaceFrame } from './surface'

type Editor = Pick<Canvas, 'title' | 'summary' | 'revision'> & {
  id: string
  surface?: Surface
  dirty: boolean
  saving?: Promise<void>
  conflict?: Canvas
  error: string
  timer?: ReturnType<typeof setTimeout>
}

export function createCanvases(threadId: string, submit: (action: AgentSchema<'UserAction'>) => void, refresh: () => void) {
  const editors = shallowReactive(new Map<string, Editor>())
  const panel = reactive({ activeId: '', expanded: false, directory: false })
  const { run, busy: switching } = useAction()
  let disposed = false

  function showDirectory() {
    panel.directory = true
    panel.expanded = true
  }

  function showEditor(id: string) {
    panel.activeId = id
    panel.directory = false
    panel.expanded = true
  }

  function restore(snapshots: Canvas[]) {
    const initial = !editors.size
    for (const snapshot of snapshots) load(snapshot)
    panel.activeId = snapshots.find(item => item.open)?.surfaceId ?? ''
    if (initial && panel.activeId) showEditor(panel.activeId)
  }

  function load(snapshot: Canvas) {
    const { surfaceId: id, title, summary, revision, operations } = snapshot
    const previous = editors.get(id)
    if (disposed || (previous && previous.revision > revision)) return
    if (previous?.dirty || previous?.saving) {
      if (revision > previous.revision && !previous.saving) previous.conflict = snapshot
      return
    }
    if (previous?.revision === revision && previous.surface) return
    previous?.surface?.dispose()
    const editor = shallowReactive<Editor>({ id, title, summary, revision, dirty: false, error: '' })
    editors.set(id, editor)
    try {
      const surface = createSurface(id, operations, submit)
      editor.surface = surface
      surface.model.dataModel.subscribe('', () => {
        if (disposed || editor.surface !== surface) return
        editor.dirty = true
        clearTimeout(editor.timer)
        editor.timer = setTimeout(() => { void flush(editor).catch(() => {}) }, 600)
      })
    } catch {
      editor.error = '编辑区加载失败，请刷新会话'
    }
  }

  async function update(frame: Extract<SurfaceFrame, { presentation: 'canvas' }>) {
    const { surfaceId, title, summary, revision, open, baseRevision, a2ui_operations: operations } = frame
    const editor = editors.get(surfaceId)
    if (operations.some(op => 'createSurface' in op)) {
      load({ surfaceId, title, summary, revision, open, operations })
      if (open) showEditor(surfaceId)
      return
    }
    if (editor && revision <= editor.revision) return
    if (editor?.surface && !editor.dirty && editor.revision === baseRevision) {
      try {
        if (operations.length) editor.surface.apply(operations)
        // Server changes also notify data subscribers. They are already persisted.
        clearTimeout(editor.timer)
        editor.dirty = false
        editor.title = title
        editor.summary = summary
        editor.revision = revision
        return
      } catch {
        editor.dirty = false
        clearTimeout(editor.timer)
      }
    }
    load(await getCanvas(threadId, surfaceId))
  }

  async function persist(editor: Editor) {
    const data = editor.surface?.data()
    editor.dirty = false
    editor.error = ''
    try {
      const saved = await saveCanvas(threadId, editor.id, { revision: editor.revision, data })
      editor.revision = saved.revision
      if (!disposed) announceChange({ kind: 'agent', threadId })
    } catch (error) {
      editor.dirty = true
      editor.error = '保存失败，请重试'
      if (error instanceof ApiError && error.status === 409 && !disposed) {
        refresh()
        const latest = await getCanvas(threadId, editor.id)
        if (latest.revision !== editor.revision) editor.conflict = latest
      }
      throw error
    }
  }

  async function flush(editor: Editor): Promise<void> {
    clearTimeout(editor.timer)
    if (editor.saving) {
      await editor.saving
      return flush(editor)
    }
    if (!editor.dirty) return
    if (disposed || !editor.surface || editor.conflict) throw new Error('请先核对编辑区内容')
    editor.saving = persist(editor).finally(() => { editor.saving = undefined })
    await editor.saving
    if (editor.dirty) await flush(editor)
  }

  async function switchCanvas(id: string | null) {
    if (id === panel.activeId) {
      showEditor(id)
      return
    }
    const current = editors.get(panel.activeId)
    const target = id === null ? current : editors.get(id)
    if (!target) return
    await run(async () => {
      if (current) {
        try {
          await flush(current)
        } catch (error) {
          panel.directory = false
          throw error
        }
      }
      if (disposed) return
      try {
        const revision = target.conflict?.revision ?? target.revision
        const saved = await saveCanvas(threadId, target.id, { revision, open: id !== null })
        if (disposed) return
        load(saved)
        if (saved.open) showEditor(saved.surfaceId)
        else {
          panel.activeId = ''
          panel.directory = true
        }
        announceChange({ kind: 'agent', threadId })
      } catch (error) {
        if (error instanceof ApiError && error.status === 409) refresh()
        throw error
      }
    })
  }

  function resolve(editor: Editor, keepLocal: boolean) {
    const latest = editor.conflict
    if (!latest) return
    const local = keepLocal ? editor.surface?.data() : undefined
    editor.dirty = false
    editor.conflict = undefined
    load(latest)
    if (local) editors.get(editor.id)?.surface?.model.dataModel.set('', local)
  }

  function context() {
    const item = editors.get(panel.activeId)
    if (!item) return {}
    if (!item.surface || item.conflict || item.dirty || item.saving) throw new Error('请先保存编辑区')
    return {
      a2uiClientDataModel: { version: 'v0.9.1' as const, surfaces: { [item.id]: item.surface.data() } },
      canvasRevisions: { [item.id]: item.revision }
    }
  }

  function dispose() {
    disposed = true
    for (const editor of editors.values()) {
      clearTimeout(editor.timer)
      editor.surface?.dispose()
    }
    editors.clear()
  }

  return {
    editors, panel, showDirectory, restore, update, switchCanvas, resolve, flush, context, dispose,
    get switching() { return switching.value },
    flushAll: () => Promise.all([...editors.values()].filter(e => e.dirty || e.saving).map(e => flush(e)))
  }
}

export type Canvases = ReturnType<typeof createCanvases>
