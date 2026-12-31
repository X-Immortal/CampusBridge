import type { Approval, Canvas } from './assistantApi'
import type { Content, QuestionCard, Reference, SteerInput } from './messages'
import { catalogItem, fields } from './cards'
import { actionReply, activityText, formAnswer, submittedForm } from './history'
import type { AgentSubscriber } from '@ag-ui/client'
import type { HarmonyAgent, UserAction } from './HarmonyAgent'

export const catalogId = 'https://campusbridge.local/a2ui/v0_9/campus_catalog.json'
const identifier = /^[A-Za-z0-9_-]{1,80}$/

export interface Projection {
  started?(): void
  message?(id: string, content: Content, references: Reference[], questionId?: string): void
  question?(card: QuestionCard, status: string, reply?: string): void
  decision?(id: string, approval: Approval, approved: boolean): void
  canvas?(event: CanvasEvent): void
  text(id: string, role: string, content: string): void
  surface(id: string, operations: string[], created: boolean): void
  remove(id: string, operation: string): void
  error(message: string): void
  activity?(label: string): void
  result?(name: string, content: string, callId: string, failed: boolean, args?: object): void
}

export interface CanvasEvent {
  surfaceId: string
  revision: number
  baseRevision?: number
  open: boolean
  a2ui_operations: unknown[]
}

export interface Pending {
  interruptId: string
  reason: 'ask_user' | 'tool_approval'
  message: string
  question?: QuestionCard
  approval?: Approval
}

interface Reply {
  references?: Reference[]
  questionId?: string
}

export type Item = { itemId: string } & (
  | ({ kind: 'message', role: 'user' | 'assistant', content: Content } & Reply)
  | ({ kind: 'form_reply', role: 'user', payload: unknown } & Reply)
  | { kind: 'question', question: QuestionCard, status: 'pending' | 'answered' | 'cancelled', replyId?: string | null }
  | { kind: 'decision', toolCallId: string, decision: 'approve' | 'reject', approval: Approval }
  | { kind: 'tool_call', toolCallId: string, name: string, arguments: object }
  | { kind: 'tool_result', toolCallId: string, status: 'success' | 'error', content: string }
  | { kind: 'surface', surfaceId: string, operations: unknown[] }
)

export interface Thread {
  timeline: Item[]
  pendingInterrupts: Pending[]
  canvases?: Canvas[]
}

export function readAction(json: string): UserAction {
  const { version, action } = JSON.parse(json)
  const { name, surfaceId, sourceComponentId, context = {} } = action ?? {}
  if (!['v0.9', 'v0.9.1'].includes(version) || ![name, surfaceId, sourceComponentId].every(
    key => typeof key === 'string' && identifier.test(key)) ||
    !context || typeof context !== 'object' || Array.isArray(context)) {
    throw new Error('A2UI 动作格式错误')
  }
  // 服务端 UserAction 只接收这四个字段，AGenUI 的 timestamp 留在本地。
  return { name, surfaceId, sourceComponentId, context }
}

export class Timeline {
  private surfaces = new Map<string, unknown[]>()
  private canvases = new Map<string, unknown[]>()
  private calls = new Map<string, { name: string, args: object }>()
  private pending: Pending[] = []

  constructor(private view: Projection) {}

  private form(id: string): unknown[] | undefined {
    return this.surfaces.get(id) ?? this.canvases.get(id)
  }

  restore(thread: Thread, agent: HarmonyAgent) {
    this.canvases = new Map(thread.canvases?.map(item => [item.surfaceId, item.operations]))
    this.pending = thread.pendingInterrupts
    agent.pendingInterrupts = this.pending.map(item => ({
      id: item.interruptId, reason: item.reason, message: item.message,
      metadata: { ...(item.reason === 'ask_user' ? item.question : item.approval) }
    }))
    this.calls.clear()
    for (const { approval } of thread.pendingInterrupts) {
      if (approval) this.calls.set(approval.toolCallId, { name: approval.actionName, args: approval.summary })
    }
    const replies = new Map<string, string>()
    const answers = new Map<string, string>()
    const questions = new Set<string>()
    for (const item of thread.timeline) {
      if (item.kind === 'tool_call') this.calls.set(item.toolCallId, { name: item.name, args: item.arguments })
      if (item.kind === 'decision') {
        this.calls.set(item.toolCallId, { name: item.approval.actionName, args: item.approval.summary })
      }
      if (item.kind === 'message' || item.kind === 'form_reply') {
        const body = item.kind === 'message' ? item.content : formAnswer(item.payload)
        if (typeof body === 'string') replies.set(item.itemId, body)
        if (item.questionId) answers.set(item.questionId, item.itemId)
      }
    }
    const retained = new Set(thread.timeline.flatMap(item => item.kind === 'surface' ? [item.surfaceId] : []))
    for (const id of this.surfaces.keys()) {
      if (!retained.has(id)) this.apply(id, [{ version: 'v0.9.1', deleteSurface: { surfaceId: id } }])
    }
    for (const item of thread.timeline) {
      if (item.kind === 'surface') this.apply(item.surfaceId, item.operations)
      else if (item.kind === 'question') {
        questions.add(item.question.questionId)
        // 旧页中的问题可能在最新一页才收到答复。
        const replyId = item.replyId ?? answers.get(item.question.questionId)
        this.view.question?.(item.question, replyId ? 'answered' : item.status, replies.get(replyId ?? ''))
      } else if (item.kind === 'decision') {
        this.view.decision?.(item.itemId, item.approval, item.decision === 'approve')
      } else if (item.kind === 'tool_result') {
        this.result(item.toolCallId, item.content, item.status === 'error')
      } else if (item.kind !== 'tool_call') {
        const body = item.kind === 'form_reply'
          ? submittedForm(item.payload, this.form(String(fields(item.payload).surfaceId))) : item.content
        if (item.role === 'user' && this.view.message) {
          this.view.message(item.itemId, body, item.references ?? [], item.questionId)
        } else if (typeof body === 'string') this.view.text(item.itemId, item.role, body)
      }
    }
    for (const item of thread.pendingInterrupts) {
      if (item.question && !questions.has(item.question.questionId)) this.view.question?.(item.question, 'pending')
    }
  }

  private result(id: string, content: string, failed: boolean): void {
    const call = this.calls.get(id)
    this.calls.delete(id)
    if (call && ['ask_user', 'show_ui', 'open_canvas', 'get_canvas', 'update_canvas'].includes(call.name)) return
    this.view.result?.(call?.name ?? '', content, id, failed, call?.args)
  }

  accepted(id: string, input: SteerInput): void {
    const user = input.messages[0]
    if (user?.role === 'user') {
      if (this.view.message) this.view.message(id, user.content as Content, input.forwardedProps?.references ?? [])
      else if (typeof user.content === 'string') this.view.text(id, 'user', user.content)
    } else if (input.forwardedProps?.userAction) {
      const action = input.forwardedProps.userAction
      const reply = actionReply(action, 'surfaceId' in action ? this.form(action.surfaceId) : undefined)
      this.view.message?.(id, reply.content, [], reply.questionId)
    }
  }

  subscribe(agent: HarmonyAgent) {
    let changed: string | undefined
    const observer: AgentSubscriber = {
      onRunStartedEvent: ({ input }) => {
        this.view.started?.()
        const id = input.messages[0]?.id ?? 'reply:' + input.runId
        const resume = input.resume?.[0]
        if (!resume) return this.accepted(id, input as SteerInput)
        const pending = this.pending.find(item => item.interruptId === resume.interruptId)
        if (pending?.question) {
          const reply = formAnswer(resume.payload)
          this.view.question?.(pending.question, 'answered', reply)
          this.view.message?.(id, reply, [], pending.question.questionId)
        } else if (pending?.approval) {
          const decision = fields(resume.payload).type
          if (decision === 'approve' || decision === 'reject') {
            this.view.decision?.(id, pending.approval, decision === 'approve')
          }
        }
      },
      onToolCallStartEvent: ({ event }) => {
        this.calls.set(event.toolCallId, { name: event.toolCallName, args: {} })
        this.view.activity?.(activityText(event.toolCallName))
      },
      onToolCallEndEvent: ({ event, toolCallName, toolCallArgs }) => {
        this.calls.set(event.toolCallId, { name: toolCallName, args: toolCallArgs })
      },
      onToolCallResultEvent: ({ event }) => {
        this.view.activity?.('')
        if (typeof event.content === 'string') this.result(event.toolCallId, event.content, false)
      },
      onTextMessageContentEvent: ({ event }) => {
        changed = event.messageId
        this.view.activity?.('')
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
        const content = event.content
        if (event.activityType === 'question') this.view.question?.(content as QuestionCard, 'pending')
        else if (event.activityType === 'a2ui-surface') {
          if (content.presentation === 'canvas') this.view.canvas?.(content as CanvasEvent)
          else if (content.presentation === 'inline') this.apply(content.surfaceId, content.a2ui_operations)
        }
      }
    }
    return agent.subscribe(observer)
  }

  private apply(id: string, raw: unknown) {
    try {
      const created = !this.surfaces.has(id)
      const chunks = surfaceChunks(id, raw, created)
      if (chunks.length === 1 && JSON.parse(chunks[0]).deleteSurface) {
        this.surfaces.delete(id)
        this.view.remove(id, chunks[0])
      } else if (chunks.length) {
        this.view.surface(id, chunks, created)
        this.surfaces.set(id, raw as unknown[])
      }
    } catch (error) {
      this.view.error((error as Error).message)
    }
  }
}

// 服务端使用 v0.9.1，AGenUI 1.10 以 v0.9 和 / 表示对应的操作和根路径。
export function surfaceChunks(id: string, raw: unknown, created = true): string[] {
  if (!identifier.test(id) || !Array.isArray(raw) || !raw.length) throw new Error('无效的 A2UI 快照')
  const chunks: string[] = []
  let exists = !created
  for (const op of raw) {
    const data = op?.createSurface ?? op?.updateComponents ?? op?.updateDataModel ?? op?.deleteSurface
    if (op?.version !== 'v0.9.1' || data?.surfaceId !== id || Object.keys(op).length !== 2) {
      throw new Error('A2UI 版本或 Surface 标识不匹配')
    }
    if (op.createSurface) {
      if (data.catalogId !== catalogId) throw new Error('未知的 A2UI 目录')
      if (exists) continue
      exists = true
    } else if (op.deleteSurface) {
      if (raw.length !== 1) throw new Error('删除 Surface 必须单独下发')
    } else if (!exists) throw new Error('尚未创建 Surface')
    if (op.updateComponents) {
      if (!Array.isArray(data.components)) throw new Error('卡片内容不完整')
      const components = data.components.map(catalogItem)
      if (components.includes(undefined)) throw new Error('暂不支持这张卡片')
      chunks.push(JSON.stringify({ version: 'v0.9', updateComponents: { ...data, components } }))
    } else if (op.updateDataModel && !data.path) {
      chunks.push(JSON.stringify({ version: 'v0.9', updateDataModel: { ...data, path: '/' } }))
    } else chunks.push(JSON.stringify({ ...op, version: 'v0.9' }))
  }
  return chunks
}
