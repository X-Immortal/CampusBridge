import type { AssistantApi, Canvas } from './assistantApi'
import type { FieldValue } from './cards'
import type { CanvasContext } from './messages'
import type { CanvasEvent } from './projection'
import { catalogId } from './projection'

type Data = Record<string, unknown>
type Components = Map<string, Data>
type Edits = Record<string, FieldValue>

export interface LocalEdit {
  revision: number
  edits: Edits
}

export interface CanvasDrafts {
  read(id: string): LocalEdit | undefined
  write(id: string, value?: LocalEdit): void
}

function object(value: unknown): value is Data {
  return !!value && typeof value === 'object' && !Array.isArray(value)
}

const indexKey = /^(0|[1-9]\d*)$/

// 与服务端 A2UI DataModel 一致，删除列表项保留索引，新建列表补齐空位。
export function patch(root: Data, path: string, value?: unknown): Data {
  if ((path && !path.startsWith('/')) || /~(?![01])/.test(path)) throw new Error('编辑路径无效')
  const keys = path.split('/').filter(Boolean).map(key => key.replace(/~1/g, '/').replace(/~0/g, '~'))
  if (keys.some(key => ['__proto__', 'constructor', 'prototype'].includes(key))) throw new Error('编辑路径无效')
  const remove = value == null
  if (!keys.length) {
    if (remove) return {}
    if (!object(value)) throw new Error('编辑区缺少完整数据')
    return value
  }
  function replace(source: unknown, depth: number): unknown {
    const key = keys[depth]
    const leaf = depth === keys.length - 1
    if (source == null) source = indexKey.test(key) ? [] : {}
    if (Array.isArray(source)) {
      const index = Number(key)
      if (remove && (!indexKey.test(key) || index >= source.length || (!leaf && source[index] == null))) return source
      if (!indexKey.test(key) || index > 10000) throw new Error('列表索引无效')
      const copy = source.slice()
      while (copy.length <= index) copy.push(null)
      copy[index] = leaf ? value ?? null : replace(source[index], depth + 1)
      return copy
    }
    if (!object(source)) {
      if (remove) return source
      throw new Error('字段类型已变化')
    }
    const current = Object.prototype.hasOwnProperty.call(source, key) ? source[key] : undefined
    if (remove && !leaf && current == null) return source
    const copy = { ...source }
    if (leaf && remove) delete copy[key]
    else copy[key] = leaf ? value : replace(current, depth + 1)
    return copy
  }
  return replace(root, 0) as Data
}

interface State {
  id: string
  open: boolean
  revision: number
  components: Components
  data: Data
}

function apply(canvas: Canvas, previous?: State): State {
  const { surfaceId: id, revision, open } = canvas
  if (!/^[a-zA-Z0-9_-]{1,80}$/.test(id) || !Number.isSafeInteger(revision) || revision < 1 ||
      typeof open !== 'boolean') throw new Error('编辑区版本无效')
  const components = new Map(previous?.components)
  let data = previous?.data
  let created = !!previous
  for (const op of canvas.operations) {
    if (!object(op) || op.version !== 'v0.9.1' || Object.keys(op).length !== 2) throw new Error('编辑区操作无效')
    const body = op.createSurface ?? op.updateComponents ?? op.updateDataModel
    if (!object(body) || body.surfaceId !== id) throw new Error('编辑区编号不一致')
    if (op.createSurface && !created && body.catalogId === catalogId && body.sendDataModel === true) created = true
    else if (created && op.updateComponents && Array.isArray(body.components)) {
      for (const component of body.components) {
        if (!object(component) || typeof component.id !== 'string') throw new Error('编辑区组件无效')
        components.set(component.id, component)
      }
    } else if (created && op.updateDataModel) data = patch(data ?? {}, String(body.path ?? ''), body.value)
    else throw new Error('编辑区操作顺序无效')
  }
  if (!data || !components.has('root')) throw new Error('编辑区内容不完整')
  return { id, revision, open, components, data }
}

export class Editor {
  private state: State
  private local?: LocalEdit
  private flight?: Promise<void>
  private timer?: ReturnType<typeof setTimeout>
  private disposed = false
  canMerge = true
  error = ''

  constructor(snapshot: Canvas, private api: Pick<AssistantApi, 'canvas' | 'saveCanvas'>,
    private thread: string, private drafts: CanvasDrafts, private changed: () => void,
    private refreshThread?: () => void) {
    this.state = apply(snapshot)
    try {
      const local = drafts.read(this.id)
      if (local && (!Number.isSafeInteger(local.revision) || !object(local.edits))) throw new Error('无效编辑')
      this.local = local
      this.reconcile()
    } catch {
      this.error = '无法恢复本机修改，已加载上次保存的内容'
    }
  }

  get id() { return this.state.id }
  get revision() { return this.state.revision }
  get open() { return this.state.open }
  get dirty() { return !!this.local }
  get conflict() { return !!this.local && (!this.canMerge || this.local.revision !== this.revision) }
  get saving() { return !!this.flight }
  get savedData(): Data { return this.state.data }
  get data(): Data {
    let result = this.state.data
    if (!this.canMerge) return result
    for (const [path, value] of Object.entries(this.local?.edits ?? {})) result = patch(result, path, value)
    return result
  }

  private reconcile(): void {
    this.canMerge = true
    if (!this.local) return
    let merged: Data
    try {
      merged = this.data
    } catch {
      this.canMerge = false
      return
    }
    // 保存响应丢失后，以新快照中实际写入的值为准。
    if (this.revision > this.local.revision && JSON.stringify(merged) === JSON.stringify(this.savedData)) {
      this.error = ''
      this.remember()
    }
  }

  get differences(): string[] {
    return Object.entries(this.local?.edits ?? {}).map(([path, value]) => {
      let original: unknown = this.state.data
      for (const token of path.slice(1).split('/')) {
        const key = token.replace(/~1/g, '/').replace(/~0/g, '~')
        original = object(original) || Array.isArray(original) ? (original as Data)[key] : undefined
      }
      return (original == null ? '未填写' : String(original)) + ' → ' + String(value)
    })
  }

  operations(): object[] {
    const surfaceId = this.id
    return [
      { version: 'v0.9.1', createSurface: { surfaceId, catalogId, sendDataModel: true } },
      { version: 'v0.9.1', updateComponents: { surfaceId, components: Array.from(this.state.components.values()) } },
      { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value: this.data } }
    ]
  }

  restore(snapshot: Canvas): void {
    if (this.disposed || snapshot.surfaceId !== this.id || snapshot.revision < this.revision) return
    this.state = apply(snapshot)
    if (!this.local) this.error = ''
    this.reconcile()
    this.changed()
  }

  async receive(event: CanvasEvent): Promise<void> {
    if (event.revision <= this.revision || this.disposed) return
    if (event.baseRevision != null && event.baseRevision !== this.revision) {
      this.restore(await this.api.canvas(this.thread, this.id))
      return
    }
    this.state = apply({ ...event, operations: event.a2ui_operations }, event.baseRevision == null ? undefined : this.state)
    this.reconcile()
    this.changed()
  }

  private remember(value?: LocalEdit): void {
    this.local = value
    try {
      this.drafts.write(this.id, value)
    } catch {
      this.error = '无法在本机保留编辑，请先保存'
    }
  }

  edit(path: string, value: FieldValue): void {
    if (this.disposed || this.conflict || !this.open) return
    const current = this.data
    if (JSON.stringify(patch(current, path, value)) === JSON.stringify(current)) return
    this.error = ''
    this.remember({ revision: this.revision, edits: { ...this.local?.edits, [path]: value } })
    this.changed()
    clearTimeout(this.timer)
    this.timer = setTimeout(() => this.flush().catch(() => {}), 500)
  }

  pause(): void {
    clearTimeout(this.timer)
  }

  resolve(keep: boolean): void {
    this.pause()
    if (this.saving || (keep && !this.canMerge)) return
    this.canMerge = true
    this.error = ''
    this.remember(keep && this.local ? { ...this.local, revision: this.revision } : undefined)
    this.changed()
  }

  async flush(open?: boolean): Promise<void> {
    clearTimeout(this.timer)
    while (this.flight) await this.flight
    if (this.disposed || this.conflict) throw new Error('请先核对编辑区的新版本')
    if (!this.local && (open === undefined || open === this.open)) return
    this.flight = this.save(open)
    this.changed()
    try {
      await this.flight
    } finally {
      this.flight = undefined
      this.changed()
    }
    if (this.local && !this.disposed) await this.flush()
  }

  private async save(open?: boolean): Promise<void> {
    const sent = this.local
    try {
      const next = await this.api.saveCanvas(this.thread, this.id, {
        revision: this.revision, data: sent ? this.data : undefined, open
      })
      if (this.disposed || next.revision < this.revision) return
      this.state = apply(next)
      this.error = ''
      this.remember(this.local === sent || !this.local ? undefined : { ...this.local, revision: next.revision })
    } catch (error) {
      this.error = '保存失败，请重试'
      if (!this.disposed && object(error) && error.status === 409) {
        if (error.code === 'BUSINESS_CONFLICT') this.restore(await this.api.canvas(this.thread, this.id))
        else {
          this.error = '助手处理结束后可重新保存'
          this.refreshThread?.()
        }
      }
      throw error
    }
  }

  dispose(): void {
    this.disposed = true
    clearTimeout(this.timer)
  }
}

export function canvasContext(editors: Editor[]): CanvasContext {
  const open = editors.filter(item => item.open)
  if (!open.length) return {}
  return {
    a2uiClientDataModel: { version: 'v0.9.1', surfaces: Object.fromEntries(open.map(item => [item.id, item.savedData])) },
    canvasRevisions: Object.fromEntries(open.map(item => [item.id, item.revision]))
  }
}
