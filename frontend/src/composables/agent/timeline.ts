import type { AgentSubscriber } from '@ag-ui/client'
import type { AgentSchema, TimelineItem } from '@/api/agent'
import type { Canvases } from './canvases'
import type { SurfaceFrame } from './surface'

export type Pending = AgentSchema<'PendingInterrupt'> & { allowedDecisions?: AgentSchema<'ApprovalDecision'>[] }
export type Timeline = {
  items: TimelineItem[]
  pending: Pending[]
  startedAt?: string
  stopped: Map<string, number>
  streaming: Set<string>
  building: Set<string>
  state: AgentSchema<'ExecutionState'>
  initiator: boolean
  notice: string
}

export function timelineEvents(log: Timeline, canvases: Canvases): AgentSubscriber {
  const uiCalls = new Set<string>()
  function put(item: TimelineItem) {
    item.turnStartedAt = log.startedAt
    const index = log.items.findIndex(existing => existing.itemId === item.itemId)
    if (index < 0) log.items.push(item)
    else log.items[index] = item
  }

  return {
    onTextMessageStartEvent({ event }) {
      log.streaming.add('message:' + event.messageId)
    },
    onTextMessageContentEvent({ event, textMessageBuffer }) {
      // AG-UI 在通知订阅者之后才会把当前分片写入缓冲区。
      put({ kind: 'message', role: 'assistant', itemId: 'message:' + event.messageId, content: textMessageBuffer + event.delta })
    },
    onTextMessageEndEvent({ event }) {
      log.streaming.delete('message:' + event.messageId)
    },
    onToolCallStartEvent({ event }) {
      if (['ask_user', 'show_ui', 'open_canvas', 'get_canvas', 'update_canvas'].includes(event.toolCallName)) {
        uiCalls.add(event.toolCallId)
      }
      put({
        kind: 'tool_call', itemId: 'call:' + event.toolCallId, toolCallId: event.toolCallId,
        name: event.toolCallName, arguments: {}
      })
    },
    onToolCallEndEvent({ event, toolCallName, toolCallArgs }) {
      put({
        kind: 'tool_call', itemId: 'call:' + event.toolCallId, toolCallId: event.toolCallId,
        name: toolCallName, arguments: toolCallArgs
      })
    },
    onToolCallResultEvent({ event }) {
      if (uiCalls.has(event.toolCallId)) {
        if (event.metadata?.status !== 'error') return
        uiCalls.delete(event.toolCallId)
      }
      put({
        kind: 'tool_result', itemId: 'result:' + event.messageId, toolCallId: event.toolCallId,
        content: typeof event.content === 'string' ? event.content : JSON.stringify(event.content),
        status: event.metadata?.status === 'error' ? 'error' : 'success'
      })
    },
    async onActivitySnapshotEvent({ event }) {
      if (event.activityType === 'question') {
        const question = event.content as AgentSchema<'QuestionCard'>
        put({ kind: 'question', itemId: 'question:' + question.questionId, question, status: 'pending' })
      }
      if (event.activityType !== 'a2ui-surface') return
      const frame = event.content as SurfaceFrame
      if (frame.presentation === 'canvas') {
        try { await canvases.update(frame) } catch { log.notice = '编辑区更新失败，请刷新会话' }
      } else {
        const itemId = 'surface:' + frame.surfaceId
        if (frame.building) log.building.add(itemId)
        else log.building.delete(itemId)
        put({ kind: 'surface', itemId, surfaceId: frame.surfaceId, operations: frame.a2ui_operations })
      }
    },
    onRunFinishedEvent(result) {
      // 保留已提交的界面与提问卡，移除临时预览和对应的生成进度。
      if (uiCalls.size || log.building.size) {
        log.items = log.items.filter(item => !log.building.has(item.itemId) &&
          !(item.kind === 'tool_call' && uiCalls.has(item.toolCallId)))
        log.building.clear()
      }
      const { finalAnswerId, durationMs } = result.event.metadata ?? {}
      if (result.outcome === 'success' && typeof finalAnswerId === 'string' && typeof durationMs === 'number') {
        const final = log.items.find(item => item.itemId === 'message:' + finalAnswerId)
        if (final?.kind === 'message' && final.role === 'assistant') final.durationMs = durationMs
      }
      if (result.outcome !== 'interrupt') log.startedAt = undefined
      log.state = result.outcome === 'interrupt' ? 'waiting' : 'idle'
      log.initiator = false
      log.pending = []
      if (result.outcome === 'interrupt') {
        log.pending = result.interrupts.map(({ id, reason, message, metadata }) => {
          const info = { interruptId: id, message: message ?? '' }
          if (reason === 'ask_user') {
            const question = metadata as AgentSchema<'QuestionCard'>
            put({ kind: 'question', itemId: 'question:' + question.questionId, question, status: 'pending' })
            return { ...info, reason, question }
          }
          const approval = metadata as AgentSchema<'ApprovalDetail'> & Pick<Pending, 'allowedDecisions'>
          return { ...info, reason: 'tool_approval', approval, allowedDecisions: approval.allowedDecisions }
        })
      }
    }
  }
}
