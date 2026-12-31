import { AssistantApi, Canvas } from './assistantApi'
import { Editor, canvasContext } from './canvas'
import { LocalCanvases } from './CanvasDrafts'
import { CanvasContext } from './messages'
import { CanvasEvent } from './projection'
import { ResultView } from './results'

export class EditorStatus {
  open: boolean
  dirty: boolean
  saving: boolean
  conflict: boolean
  canMerge: boolean
  error: string
  label: string

  constructor(editor: Editor) {
    this.open = editor.open
    this.dirty = editor.dirty
    this.saving = editor.saving
    this.conflict = editor.conflict
    this.canMerge = editor.canMerge
    this.error = editor.error
    this.label = this.conflict ? '有新版本' : this.error || (this.saving ? '正在保存' :
      this.dirty ? '未保存' : this.open ? '已自动保存' : '已关闭')
  }
}

@ObservedV2
export class CanvasModel {
  @Trace editors: Editor[] = []
  @Trace selected?: Editor
  @Trace status: Map<string, EditorStatus> = new Map()
  @Trace expanded: boolean = false
  @Trace draftReceipt?: ResultView
  private api: AssistantApi
  private thread: string
  private refreshThread: () => void
  private drafts: LocalCanvases
  private incoming: Promise<void> = Promise.resolve()
  private disposed: boolean = false

  constructor(api: AssistantApi, directory: string, user: number, thread: string, refreshThread: () => void) {
    this.api = api
    this.thread = thread
    this.refreshThread = refreshThread
    this.drafts = new LocalCanvases(directory, user, thread)
  }

  private snapshot(value: Canvas): Editor {
    let editor = this.editors.find(item => item.id === value.surfaceId)
    if (editor) editor.restore(value)
    else {
      const created: Editor = new Editor(value, this.api, this.thread, this.drafts, () => {
        this.status.set(created.id, new EditorStatus(created))
      }, this.refreshThread)
      this.status.set(created.id, new EditorStatus(created))
      this.editors.push(created)
      editor = created
    }
    return editor
  }

  restore(values: Canvas[], idle: boolean): void {
    this.incoming = this.incoming.catch(() => {})
    if (!idle) this.editors.forEach(item => item.pause())
    values.forEach(value => this.snapshot(value))
    if (!this.selected) this.selected = this.editors.find(item => item.open) ?? this.editors[0]
  }

  receive(event: CanvasEvent): Promise<void> {
    this.incoming = this.incoming.catch(() => {}).then(async () => {
      if (this.disposed) return
      let editor = this.editors.find(item => item.id === event.surfaceId)
      if (editor) await editor.receive(event)
      else if (event.baseRevision != null) {
        const latest = await this.api.canvas(this.thread, event.surfaceId)
        if (this.disposed) return
        editor = this.snapshot(latest)
      } else {
        editor = this.snapshot({ surfaceId: event.surfaceId, operations: event.a2ui_operations,
          revision: event.revision, open: event.open })
      }
      if (!this.expanded) this.selected = editor
    })
    return this.incoming
  }

  async context(save: boolean): Promise<CanvasContext> {
    await this.incoming
    if (save) {
      for (const editor of this.editors) {
        if (this.disposed) throw new Error('会话已关闭')
        await editor.flush()
      }
    }
    return canvasContext(this.editors)
  }

  close(): void {
    this.disposed = true
    this.editors.forEach(item => item.dispose())
  }
}
