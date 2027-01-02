import type { AgentSchema, TimelineItem } from '@/api/agent'
import { formResult } from './form'
import { isBusinessAction } from './receipt'
import type { Pending, Timeline } from './timeline'

export type PendingApproval = Pending & { approval: AgentSchema<'ApprovalDetail'> }

export type TurnTimer = {
  kind: 'timer'
  itemId: string
  start: string
  duration?: number
  collapsible: boolean
}

function isInput(item: TimelineItem) {
  return item.kind === 'form_reply' || (item.kind === 'message' && item.role === 'user')
}

export function indexTimeline(log: Timeline) {
  const calls = new Map<string, AgentSchema<'ToolCallItem'>>()
  const completedCalls = new Set<string>()
  const questions = new Map<string, AgentSchema<'QuestionCard'>>()
  const submitted = new Set<string>()
  const pendingQuestions = new Map<string, Pending & { question: AgentSchema<'QuestionCard'> }>()
  const approvals: PendingApproval[] = []
  const durations = new Map<string, number>()

  for (const item of log.items) {
    switch (item.kind) {
      case 'message':
        if (item.role === 'assistant' && item.turnStartedAt && item.durationMs != null) {
          durations.set(item.turnStartedAt, item.durationMs)
        }
        break
      case 'tool_call': calls.set(item.toolCallId, item); break
      case 'tool_result':
      case 'decision': completedCalls.add(item.toolCallId); break
      case 'question': {
        const card = item.question
        questions.set(card.questionId, card)
        break
      }
      case 'form_reply': {
        const id = surfaceId(item.payload)
        if (id) submitted.add(id)
      }
    }
  }

  // 同步问题可能在当前历史页之外，仍可通过中断信息回答。
  for (const pending of log.pending) {
    if (pending.question) pendingQuestions.set(pending.question.questionId, { ...pending, question: pending.question })
    if (pending.approval) approvals.push({ ...pending, approval: pending.approval })
  }

  function reply({ payload }: AgentSchema<'FormReply'>) {
    const id = surfaceId(payload)
    return formResult(payload, id ? log.surfaces.get(id) : undefined)
  }

  return { calls, completedCalls, questions, pendingQuestions, approvals, submitted, durations, reply }
}

function surfaceId(payload: AgentSchema<'FormReply'>['payload']) {
  if (payload && typeof payload === 'object' && 'surfaceId' in payload && typeof payload.surfaceId === 'string') {
    return payload.surfaceId
  }
}

// 每轮只在首条输入下方计时，后续补充和答复沿用同一行。
export function turnRows(log: Timeline, index: ReturnType<typeof indexTimeline>, expanded: Set<string>) {
  const { calls, durations } = index
  const rows: (TimelineItem | TurnTimer)[] = []
  const timers = new Map<string, TurnTimer>()
  const latest = log.startedAt ?? log.items.at(-1)?.turnStartedAt
  function addTimer(start: string) {
    const timer: TurnTimer = {
      kind: 'timer', itemId: 'timer:' + start, start, collapsible: false,
      duration: durations.get(start) ?? log.stopped.get(start)
    }
    timers.set(start, timer)
    rows.push(timer)
    return timer
  }

  for (const item of log.items) {
    const start = item.turnStartedAt
    if (!start) {
      rows.push(item)
      continue
    }
    if (!timers.has(start) && isInput(item)) {
      rows.push(item)
      addTimer(start)
      continue
    }
    const timer = timers.get(start) ?? addTimer(start)
    // 停止后再继续会另起一轮。上一轮只收起工具过程，保留中断前的正文。
    const finished = durations.has(start)
    if (finished || start !== latest) {
      const query = item.kind === 'tool_result' && item.status === 'success' && calls.get(item.toolCallId)
      if ((finished && item.kind === 'message' && item.role === 'assistant' && item.durationMs == null)
        || item.kind === 'decision'
        || (query && !isBusinessAction(query.name))) {
        timer.collapsible = true
        if (!expanded.has(start)) continue
      }
    }
    rows.push(item)
  }
  if (log.startedAt && !timers.has(log.startedAt)) addTimer(log.startedAt)
  for (const [id, pending] of index.pendingQuestions) {
    if (!index.questions.has(id)) {
      rows.push({ kind: 'question', question: pending.question, itemId: 'question:' + id, status: 'pending' })
    }
  }
  return rows.filter(row => row.kind !== 'timer' || row.start === log.startedAt || row.duration != null || row.collapsible)
}
