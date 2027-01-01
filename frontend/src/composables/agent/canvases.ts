import { reactive, shallowReactive } from 'vue'
import { getCanvas, saveCanvas, type AgentSchema, type Canvas } from '@/api/agent'
import { announceChange } from '@/composables/tabChanges'
import { ApiError } from '@/api/http'
import { createSurface, type Surface, type SurfaceFrame } from './surface'

type Editor = Pick<Canvas, 'title' | 'summary' | 'revision' | 'open'> & {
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
  const panel = reactive({ selected: '', expanded: false, directory: false })
  let disposed = false

  function showDirectory() {
    panel.directory = true
    panel.expanded = true
  }

  function select(id: string) {
    panel.selected = id
    panel.directory = false
    panel.expanded = true
  }

  function load(snapshot: Canvas, reveal = false) {
    const { surfaceId: id, title, summary, revision, open, operations } = snapshot
    const previous = editors.get(id)
    if (disposed || (previous && previous.revision > revision)) return
    if (previous?.dirty || previous?.saving) {
      if (revision > previous.revision && !previous.saving) previous.conflict = snapshot
      return
    }
    if (previous?.revision === revision && previous.surface) {
      if (reveal && open) select(id)
      return
    }
    previous?.surface?.dispose()
    const editor = shallowReactive<Editor>({ id, title, summary, revision, open, dirty: false, error: '' })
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
    if (open && (reveal || (!panel.selected && !panel.directory))) select(id)
  }

  async function update(frame: Extract<SurfaceFrame, { presentation: 'canvas' }>) {
    const { surfaceId, title, summary, revision, open, baseRevision, a2ui_operations: operations } = frame
    const editor = editors.get(surfaceId)
    if (operations.some(op => 'createSurface' in op)) {
      load({ surfaceId, title, summary, revision, open, operations }, true)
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
        editor.open = open
        return
      } catch {
        editor.dirty = false
        clearTimeout(editor.timer)
      }
    }
    load(await getCanvas(threadId, surfaceId))
  }

  async function persist(editor: Editor, open?: boolean) {
    const data = editor.dirty ? editor.surface?.data() : undefined
    editor.dirty = false
    editor.error = ''
    try {
      const saved = await saveCanvas(threadId, editor.id, { revision: editor.revision, data, open })
      editor.revision = saved.revision
      editor.open = saved.open
      if (!disposed) announceChange({ kind: 'agent', threadId })
    } catch (error) {
      editor.dirty ||= !!data
      editor.error = '保存失败，请重试'
      if (error instanceof ApiError && error.status === 409 && !disposed) {
        refresh()
        const latest = await getCanvas(threadId, editor.id)
        if (latest.revision !== editor.revision) editor.conflict = latest
      }
      throw error
    }
  }

  async function flush(editor: Editor, open?: boolean): Promise<void> {
    clearTimeout(editor.timer)
    if (editor.saving) {
      await editor.saving
      return flush(editor, open)
    }
    if (disposed || !editor.surface || editor.conflict) throw new Error('请先核对编辑区内容')
    if (!editor.dirty && open === undefined) return
    editor.saving = persist(editor, open).finally(() => { editor.saving = undefined })
    await editor.saving
    if (editor.dirty) await flush(editor)
  }

  async function toggle(editor: Editor) {
    await flush(editor, !editor.open)
    if (panel.selected === editor.id && !editor.open) {
      panel.selected = [...editors.values()].find(item => item.open)?.id ?? ''
      if (!panel.selected) panel.directory = true
    }
  }

  function resolve(editor: Editor, keepLocal: boolean) {
    const latest = editor.conflict
    if (!latest) return
    const local = keepLocal ? editor.surface?.data() : undefined
    editor.dirty = false
    editor.conflict = undefined
    load(latest, true)
    if (local) editors.get(editor.id)?.surface?.model.dataModel.set('', local)
  }

  function context() {
    const open = [...editors.values()].filter(item => item.open)
    if (!open.length) return {}
    const surfaces = Object.fromEntries(open.map(item => {
      if (!item.surface || item.conflict || item.dirty || item.saving) throw new Error('请先保存编辑区')
      return [item.id, item.surface.data()]
    }))
    return {
      a2uiClientDataModel: { version: 'v0.9.1' as const, surfaces },
      canvasRevisions: Object.fromEntries(open.map(item => [item.id, item.revision]))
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
    editors, panel, select, showDirectory, load, update, toggle, resolve, flush, context, dispose,
    flushAll: () => Promise.all([...editors.values()].filter(e => e.dirty || e.saving).map(e => flush(e)))
  }
}

export type Canvases = ReturnType<typeof createCanvases>
