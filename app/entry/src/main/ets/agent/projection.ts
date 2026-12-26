import { catalogItem } from './cards'
import { activityText, formAnswer } from './history'
import type { AgentSubscriber } from '@ag-ui/client'
import type { HarmonyAgent, UserAction } from './HarmonyAgent'

export const catalogId = 'https://campusbridge.local/a2ui/v0_9/campus_catalog.json'
const identifier = /^[A-Za-z0-9_-]{1,80}$/

export interface Projection {
  text(id: string, role: string, content: string): void
  surface(id: string, operations: string[], created: boolean): void
  remove(id: string, operation: string): void
  error(message: string): void
  activity?(label: string): void
  result?(name: string, content: string): void
}

export interface Pending {
  interruptId: string
  reason: 'ask_user' | 'tool_approval' | 'CONNECTION_RETRY' | 'AUTHENTICATION_REQUIRED'
  message: string
  surfaceId: string
  approvalId?: string
}

export interface Thread {
  timeline: Array<
    { kind: 'message', itemId: string, role: 'user' | 'assistant', content: string } |
    { kind: 'form_reply', itemId: string, role: 'user', payload: unknown } |
    { kind: 'surface', surfaceId: string, operations: unknown[] }
  >
  pendingInterrupt: Pending | null
}

export function readAction(json: string): UserAction {
  const { version, action } = JSON.parse(json)
  const { name, surfaceId, sourceComponentId, context = {} } = action ?? {}
  if (version !== 'v0.9' || ![name, surfaceId, sourceComponentId].every(
    key => typeof key === 'string' && identifier.test(key)) ||
    !context || typeof context !== 'object' || Array.isArray(context)) {
    throw new Error('A2UI 动作格式错误')
  }
  // 服务端 UserAction 只接收这四个字段，AGenUI 的 timestamp 留在本地。
  return { name, surfaceId, sourceComponentId, context }
}

export class Timeline {
  private surfaces = new Set<string>()

  constructor(private view: Projection) {}

  restore(thread: Thread, agent: HarmonyAgent) {
    const pending = thread.pendingInterrupt
    agent.pendingInterrupts = pending ? [{
      id: pending.interruptId, reason: pending.reason, message: pending.message,
      metadata: { surfaceId: pending.surfaceId, approvalId: pending.approvalId }
    }] : []
    const retained = new Set(thread.timeline.flatMap(item => item.kind === 'surface' ? [item.surfaceId] : []))
    for (const id of this.surfaces) {
      if (!retained.has(id)) this.apply(id, [{ version: 'v0.9', deleteSurface: { surfaceId: id } }])
    }
    for (const item of thread.timeline) {
      if (item.kind === 'surface') this.apply(item.surfaceId, item.operations)
      else this.view.text(item.itemId, item.role,
        item.kind === 'form_reply' ? formAnswer(item.payload) : item.content)
    }
  }

  subscribe(agent: HarmonyAgent) {
    let changed: string | undefined
    const calls = new Map<string, string>()
    const observer: AgentSubscriber = {
      onRunStartedEvent: () => { calls.clear() },
      onToolCallStartEvent: ({ event }) => {
        calls.set(event.toolCallId, event.toolCallName)
        this.view.activity?.(activityText(event.toolCallName))
      },
      onToolCallResultEvent: ({ event }) => {
        this.view.activity?.('')
        const name = calls.get(event.toolCallId)
        calls.delete(event.toolCallId)
        if (name && typeof event.content === 'string') this.view.result?.(name, event.content)
      },
      onTextMessageContentEvent: ({ event }) => {
        changed = event.messageId
        this.view.activity?.('')
      },
      onNewMessage: ({ message }) => {
        if (message.role === 'user' && typeof message.content === 'string') {
          this.view.text(message.id, 'user', message.content)
        }
      },
      onMessagesChanged: ({ messages }) => {
        if (!changed) return
        const last = messages[messages.length - 1]
        const message = last?.id === changed ? last : messages.find(item => item.id === changed)
        changed = undefined
        if (message?.role === 'assistant' && typeof message.content === 'string') {
          this.view.text(message.id, 'assistant', message.content)
        }
      },
      onActivitySnapshotEvent: ({ event }) => {
        if (event.activityType === 'a2ui-surface') {
          this.apply(event.messageId, event.content.a2ui_operations)
        }
      }
    }
    return agent.subscribe(observer)
  }

  private apply(id: string, raw: unknown) {
    if (!identifier.test(id) || !Array.isArray(raw) || !raw.length) return this.view.error('无效的 A2UI 快照')
    const chunks: string[] = []
    const created = !this.surfaces.has(id)
    let exists = !created
    for (const op of raw) {
      const data = op?.createSurface ?? op?.updateComponents ?? op?.updateDataModel ?? op?.deleteSurface
      if (op?.version !== 'v0.9' || data?.surfaceId !== id || Object.keys(op).length !== 2) {
        return this.view.error('A2UI 版本或 Surface 标识不匹配')
      }
      if (op.createSurface) {
        if (data.catalogId !== catalogId) return this.view.error('未知的 A2UI 目录')
        if (exists) continue
        exists = true
      } else if (op.deleteSurface) {
        if (raw.length !== 1) return this.view.error('删除 Surface 必须单独下发')
        this.surfaces.delete(id)
        this.view.remove(id, JSON.stringify(op))
        return
      } else if (!exists) return this.view.error('尚未创建 Surface')
      if (op.updateComponents) {
        if (!Array.isArray(data.components)) return this.view.error('卡片内容不完整')
        const components = data.components.map(catalogItem)
        if (components.includes(undefined)) return this.view.error('暂不支持这张卡片')
        chunks.push(JSON.stringify({ version: op.version, updateComponents: { ...data, components } }))
        continue
      }
      // AGenUI 的根路径使用 /，服务端完整快照使用空 JSON Pointer。
      if (op.updateDataModel && data.path === '') {
        chunks.push(JSON.stringify({ version: op.version, updateDataModel: { ...data, path: '/' } }))
      } else chunks.push(JSON.stringify(op))
    }
    if (chunks.length) {
      this.view.surface(id, chunks, created)
      this.surfaces.add(id)
    }
  }
}
