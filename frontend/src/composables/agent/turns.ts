import type { AgentSchema, TimelineItem } from '@/api/agent'
import { formResult } from './form'
import { isBusinessAction } from './receipt'
import type { Pending, Timeline } from './timeline'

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
  const firstQuestionByTurn = new Map<string, string>()
  const groupedQuestions = new Set<string>()
  const answerable = new Map<string, AgentSchema<'QuestionCard'>>()
  const submitted = new Set<string>()
  const pendingQuestions = new Map<string, Pending>()
  const durations = new Map<string, number>()
  let latestInput: TimelineItem | undefined

  // 同轮其他卡片答完后，最后一张仍需确认发送。
  function trackQuestion(id: string, turn?: string | null) {
    const key = turn ?? log.startedAt ?? ''
    const first = firstQuestionByTurn.get(key)
    if (first) {
      groupedQuestions.add(first)
      groupedQuestions.add(id)
    } else firstQuestionByTurn.set(key, id)
  }

  for (const item of log.items) {
    if (log.startedAt && item.turnStartedAt === log.startedAt && isInput(item)) latestInput = item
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
        trackQuestion(card.questionId, item.turnStartedAt)
        if (item.status === 'pending' && card.mode === 'async') answerable.set(card.questionId, card)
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
    if (!pending.question) continue
    if (!questions.has(pending.question.questionId)) trackQuestion(pending.question.questionId, log.startedAt)
    pendingQuestions.set(pending.question.questionId, pending)
    answerable.set(pending.question.questionId, pending.question)
  }

  function reply({ questionId, payload }: AgentSchema<'FormReply'>) {
    if (questionId) {
      const card = questions.get(questionId)
      return { data: payload, labels: card && Object.fromEntries(card.questions.map(q => [q.id, q.prompt])) }
    }
    const id = surfaceId(payload)
    return formResult(payload, id ? log.surfaces.get(id) : undefined)
  }

  return { calls, completedCalls, questions, pendingQuestions, groupedQuestions, answerable, submitted, durations, latestInput, reply }
}

function surfaceId(payload: AgentSchema<'FormReply'>['payload']) {
  if (payload && typeof payload === 'object' && 'surfaceId' in payload && typeof payload.surfaceId === 'string') {
    return payload.surfaceId
  }
}

// 用户答复、审批和业务回执保留在原位置。
export function turnRows(log: Timeline, index: ReturnType<typeof indexTimeline>, expanded: Set<string>) {
  const { calls, durations, latestInput } = index
  const rows: (TimelineItem | TurnTimer)[] = []
  const timers = new Map<string, TurnTimer>()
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
    if (!start || (start !== log.startedAt && !durations.has(start) && !log.stopped.has(start))) {
      rows.push(item)
      continue
    }
    // 追加要求后，运行提示跟到最新输入下方，计时起点不变。
    const activeInput = start === log.startedAt ? latestInput : undefined
    if (!timers.has(start) && (activeInput || isInput(item))) {
      rows.push(item)
      if (!activeInput || item === activeInput) addTimer(start)
      continue
    }
    const timer = timers.get(start) ?? addTimer(start)
    if (durations.has(start)) {
      const query = item.kind === 'tool_result' && item.status === 'success' && calls.get(item.toolCallId)
      if ((item.kind === 'message' && item.role === 'assistant' && item.durationMs == null)
        || (query && !isBusinessAction(query.name))) {
        timer.collapsible = true
        if (!expanded.has(start)) continue
      }
    }
    rows.push(item)
  }
  if (log.startedAt && !timers.has(log.startedAt)) addTimer(log.startedAt)
  for (const [id, pending] of index.pendingQuestions) {
    if (pending.question && !index.questions.has(id)) {
      rows.push({ kind: 'question', question: pending.question, itemId: 'question:' + id, status: 'pending' })
    }
  }
  return rows
}
