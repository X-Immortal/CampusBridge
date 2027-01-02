import type { UserMessage } from '@ag-ui/core'
import type { AgentSchema, QuestionReply, TimelineItem } from '@/api/agent'
import type { RunInput } from '@/api/agent-stream'
import type { Canvases } from './canvases'
import type { Pending, Timeline } from './timeline'

export type Picture = { type: 'image'; source: { type: 'data'; mimeType: string; value: string } }
export type Message = { content: string | (Picture | { type: 'text'; text: string })[] }
export type Command =
  | { type: 'message'; message: Message; restore: () => void }
  | { type: 'action'; action: AgentSchema<'UserAction'> }
  | { type: 'continue' }
  | { type: 'resume'; interrupt: Pending; payload: QuestionReply | null }

export function buildInput(command: Command, messageId: string, canvases: Canvases): RunInput {
  if (command.type === 'resume') {
    const { interrupt: { interruptId }, payload } = command
    const entry = payload === null ? { interruptId, status: 'cancelled' as const } : { interruptId, status: 'resolved' as const, payload }
    return { messages: [], resume: [entry] }
  }
  const messages: UserMessage[] = command.type === 'message'
    ? [{ role: 'user', id: messageId, content: command.message.content }]
    : []
  return {
    messages,
    forwardedProps: {
      ...canvases.context(), continue: command.type === 'continue',
      userAction: command.type === 'action' ? command.action : undefined
    }
  }
}

function localDecision(approval: AgentSchema<'ApprovalDetail'>, decision: AgentSchema<'ApprovalDecision'>, id: string): TimelineItem {
  return { kind: 'decision', approval, toolCallId: approval.toolCallId, itemId: 'decision:' + id, decision }
}

function localReply(command: Exclude<Command, { type: 'message' }>, id: string): TimelineItem | undefined {
  if (command.type === 'continue') return
  if (command.type === 'resume') {
    const { payload, interrupt: { approval } } = command
    if (payload === null) return
    if (approval) return localDecision(approval, payload.type === 'approve' ? 'approve' : 'reject', id)
    return { kind: 'form_reply', role: 'user', itemId: 'form_reply:' + id, questionId: command.interrupt.question?.questionId, payload }
  }
  return { kind: 'form_reply', role: 'user', itemId: 'form_reply:' + id, payload: command.action }
}

function finishQuestion(log: Timeline, questionId: string, replyId?: string) {
  const question = log.items.find(row => row.kind === 'question' && row.question.questionId === questionId)
  if (question?.kind === 'question') {
    question.status = replyId ? 'answered' : 'cancelled'
    question.replyId = replyId
  }
}

export function acceptInput(log: Timeline, command: Command, messageId: string) {
  if (command.type === 'message') {
    const index = log.items.findIndex(row => row.itemId === 'message:' + messageId)
    const input = log.items[index]
    if (input && !input.turnStartedAt) input.turnStartedAt = log.startedAt
    const decisions: TimelineItem[] = []
    for (const { question, approval, interruptId } of log.pending) {
      if (question) finishQuestion(log, question.questionId)
      if (approval) {
        const item = localDecision(approval, 'reject', interruptId)
        item.turnStartedAt = log.startedAt
        decisions.push(item)
      }
    }
    if (decisions.length) log.items.splice(index, 0, ...decisions)
    log.pending = []
    return
  }
  const item = localReply(command, messageId)
  if (item && !log.items.some(row => row.itemId === item.itemId)) {
    item.turnStartedAt = log.startedAt
    log.items.push(item)
  }
  if (command.type === 'resume') {
    if (command.interrupt.question) finishQuestion(log, command.interrupt.question.questionId, item?.itemId)
    log.pending = log.pending.filter(p => p.interruptId !== command.interrupt.interruptId)
  }
}
