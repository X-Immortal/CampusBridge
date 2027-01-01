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

// Keep user replies, approvals and business receipts at their original positions.
export function turnRows(log: Timeline, calls: Map<string, AgentSchema<'ToolCallItem'>>, expanded: Set<string>) {
  const completed = new Map<string, number>()
  for (const item of log.items) {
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
    if (!timers.has(start) && (item.kind === 'form_reply' || (item.kind === 'message' && item.role === 'user'))) {
      rows.push(item)
      addTimer(start)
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
