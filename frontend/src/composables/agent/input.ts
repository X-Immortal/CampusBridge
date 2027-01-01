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

function localReply(command: Exclude<Command, { type: 'message' }>, id: string): TimelineItem | undefined {
  if (command.type === 'continue') return
  if (command.type === 'resume') {
    const { payload, interrupt: { approval } } = command
    if (payload === null) return
    if (approval) {
      return {
        kind: 'decision', approval, toolCallId: approval.toolCallId, itemId: 'decision:' + id,
        decision: payload.type === 'approve' ? 'approve' : 'reject'
      }
    }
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
    const input = log.items.find(row => row.itemId === 'message:' + messageId)
    if (input && !input.turnStartedAt) input.turnStartedAt = log.startedAt
    for (const pending of log.pending) {
      if (pending.question) finishQuestion(log, pending.question.questionId)
    }
    log.pending = log.pending.filter(pending => !pending.question)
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
