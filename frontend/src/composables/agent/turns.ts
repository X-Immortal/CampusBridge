import type { AgentSchema, TimelineItem } from '@/api/agent'
import { isBusinessAction } from './receipt'
import type { Timeline } from './timeline'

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

// Keep user replies, approvals and business receipts at their original positions.
export function turnRows(log: Timeline, calls: Map<string, AgentSchema<'ToolCallItem'>>, expanded: Set<string>) {
  const completed = new Map<string, number>()
  let latestInput: TimelineItem | undefined
  for (const item of log.items) {
    if (log.startedAt && item.turnStartedAt === log.startedAt && isInput(item)) latestInput = item
    if (item.kind === 'message' && item.role === 'assistant' && item.turnStartedAt && item.durationMs != null) {
      completed.set(item.turnStartedAt, item.durationMs)
    }
  }

  const rows: (TimelineItem | TurnTimer)[] = []
  const timers = new Map<string, TurnTimer>()
  function addTimer(start: string) {
    const timer: TurnTimer = {
      kind: 'timer', itemId: 'timer:' + start, start, collapsible: false,
      duration: completed.get(start) ?? log.stopped.get(start)
    }
    timers.set(start, timer)
    rows.push(timer)
    return timer
  }

  for (const item of log.items) {
    const start = item.turnStartedAt
    if (!start || (start !== log.startedAt && !completed.has(start) && !log.stopped.has(start))) {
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
    if (completed.has(start)) {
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
  return rows
}
