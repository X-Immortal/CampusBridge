import { markRaw, reactive } from 'vue'
import type { UserMessage } from '@ag-ui/core'
import { steer, stopRun, threadDetail, type Action, type AgentSchema, type Reference, type TimelineItem } from '@/api/agent'
import { streamRun, type RunInput } from '@/api/agent-stream'
import { ApiError } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import { announceChange } from '@/composables/tabChanges'
import { errorMessage } from '@/composables/useRequest'
import { createCanvases } from './canvases'
import { timelineEvents, type Pending, type Timeline } from './timeline'

export type Picture = { type: 'image'; source: { type: 'data'; mimeType: string; value: string } }
export type Message = { content: string | (Picture | { type: 'text'; text: string })[]; references: Reference[] }
type Command =
  | { type: 'message'; message: Message; restore: () => void }
  | { type: 'action'; action: Action }
  | { type: 'continue' }
  | { type: 'resume'; interrupt: Pending; payload: AgentSchema<'Answer'> }

function rejected(error: unknown) {
  return error instanceof ApiError && (error.code === 'SERVICE_UNAVAILABLE' ||
    (error.status !== undefined && error.status >= 400 && error.status < 500 && error.status !== 408))
}

function localReply(command: Exclude<Command, { type: 'message' }>, id: string): TimelineItem | undefined {
  if (command.type === 'continue') return
  if (command.type === 'resume' && command.interrupt.approval) {
    const approval = command.interrupt.approval
    return {
      kind: 'decision', approval, toolCallId: approval.toolCallId, itemId: 'decision:' + id,
      decision: typeof command.payload === 'object' && command.payload.type === 'approve' ? 'approve' : 'reject'
    }
  }
  const answer = command.type === 'resume'
    ? { questionId: command.interrupt.question?.questionId, answer: command.payload }
    : 'questionId' in command.action ? command.action : { questionId: undefined, answer: command.action }
  return { kind: 'form_reply', role: 'user', itemId: 'form_reply:' + id, questionId: answer.questionId, payload: answer.answer }
}

export function createConversation(id: string, directory: {
  started: () => void
  loaded: (detail: AgentSchema<'ThreadDetail'>) => void
}) {
  const session = useSessionStore()
  const version = session.sessionVersion
  let disposed = false
  let stream: AbortController | undefined
  const current = () => !disposed && session.isCurrent(version)
  const announce = () => announceChange({ kind: 'agent', threadId: id })
  const log = reactive<Timeline>({
    items: [], pending: [], state: 'idle', initiator: false, notice: '',
    streaming: new Set(), building: new Set(), stopped: new Map()
  })
  const view = reactive({
    id, title: '', loaded: false, loading: false, older: false, next: null as string | null,
    busy: false, stopping: false, connected: false, steerUnconfirmed: false, canContinue: false, error: '', top: 0, follow: true, anchorId: ''
  })
  const canvases = createCanvases(id, action => { void send({ type: 'action', action }) }, () => { void refresh() })
  let generation = 0

  async function refresh() {
    if (!current() || view.connected) return
    const request = ++generation
    view.loading = true
    try {
      const detail = await threadDetail(id)
      if (!current() || request !== generation) return
      log.streaming.clear()
      log.building.clear()
      const first = detail.hasMore && !view.error && !view.steerUnconfirmed
        ? log.items.findIndex(item => item.itemId === detail.nextBefore) : -1
      if (first > 0) log.items.splice(first, log.items.length - first, ...detail.timeline)
      else {
        log.items = detail.timeline
        view.next = detail.nextBefore
      }
      view.anchorId = ''
      log.startedAt = detail.turnStartedAt ?? undefined
      if (log.startedAt) log.stopped.delete(log.startedAt)
      log.state = detail.executionState
      log.pending = detail.pendingInterrupts
      log.initiator = detail.isInitiator
      view.canContinue = detail.canContinue
      detail.canvases.forEach(snapshot => canvases.load(snapshot))
      view.title = detail.title ?? ''
      directory.loaded(detail)
      view.loaded = true
      view.error = ''
      view.steerUnconfirmed = false
    } catch (error) {
      if (current() && request === generation) view.error = errorMessage(error)
    } finally {
      if (request === generation) view.loading = false
    }
  }

  async function loadOlder() {
    if (view.older || !view.next) return
    const before = view.next
    view.older = true
    try {
      const detail = await threadDetail(id, before)
      if (!current() || before !== view.next) return
      log.items.unshift(...detail.timeline)
      view.next = detail.nextBefore
    } catch (error) {
      log.notice = errorMessage(error)
    } finally {
      view.older = false
    }
  }

  function accepted(command: Command, messageId: string) {
    if (command.type === 'message') {
      const input = log.items.find(row => row.itemId === 'message:' + messageId)
      if (input && !input.turnStartedAt) input.turnStartedAt = log.startedAt
      return
    }
    const item = localReply(command, messageId)
    if (item && !log.items.some(row => row.itemId === item.itemId)) {
      item.turnStartedAt = log.startedAt
      log.items.push(item)
    }
    if (item?.kind === 'form_reply' && item.questionId) {
      const question = log.items.find(row => row.kind === 'question' && row.question.questionId === item.questionId)
      if (question?.kind === 'question') {
        question.status = 'answered'
        question.replyId = item.itemId
      }
    }
    if (command.type === 'resume') log.pending = log.pending.filter(p => p.interruptId !== command.interrupt.interruptId)
  }

  function buildInput(command: Command, messageId: string): RunInput {
    if (command.type === 'resume') {
      return { messages: [], resume: [{ interruptId: command.interrupt.interruptId, status: 'resolved', payload: command.payload }] }
    }
    const messages: UserMessage[] = command.type === 'message'
      ? [{ role: 'user', id: messageId, content: command.message.content }]
      : []
    return {
      messages,
      forwardedProps: {
        ...canvases.context(), continue: command.type === 'continue',
        references: command.type === 'message' ? command.message.references : undefined,
        userAction: command.type === 'action' ? command.action : undefined
      }
    }
  }

  function freezeTimer() {
    if (log.startedAt) {
      log.stopped.set(log.startedAt, Math.max(0, Date.now() - Date.parse(log.startedAt)))
      log.startedAt = undefined
    }
  }

  async function run(command: Command, input: RunInput, messageId: string) {
    const connection = new AbortController()
    stream = connection
    view.connected = true
    let started = false
    const token = session.accessToken
    const events = timelineEvents(log, canvases)

    // 收到终止事件就可发起下一轮，旧连接可能稍后才关闭。
    function endStream() {
      stream = undefined
      view.connected = false
      log.streaming.clear()
      if (!started) view.busy = false
    }

    try {
      await streamRun(id, input, {
        ...events,
        onRunStartedEvent({ event }) {
          started = true
          const start = event.metadata?.turnStartedAt
          if (typeof start === 'string') log.startedAt = start
          log.state = 'running'
          log.initiator = true
          view.canContinue = false
          accepted(command, messageId)
          if (current()) {
            directory.started()
            announce()
          }
          view.busy = false
        },
        onRunFinishedEvent(result) {
          endStream()
          view.canContinue = false
          if (current()) announce()
          return events.onRunFinishedEvent?.(result)
        },
        async onRunErrorEvent({ event }) {
          if (event.code === 'abort' || !current()) return
          endStream()
          freezeTimer()
          log.state = 'idle'
          log.initiator = false
          log.pending = []
          log.notice = event.code === 'RUN_CANCELLED' ? '已停止' : event.message
          announce()
          if (event.code === 'AUTHENTICATION_REQUIRED') {
            await session.renewSession(version, token).catch(() => {})
          }
          await refresh()
        }
      }, connection.signal)
    } catch (error) {
      if (stream === connection && !started && rejected(error)) {
        endStream()
        throw error
      }
    }
    if (stream === connection && current()) {
      endStream()
      freezeTimer()
      view.error = '连接已中断'
    }
  }

  async function send(command: Command) {
    const running = log.state === 'running'
    if (!current() || view.busy || view.stopping || !view.loaded || view.error ||
      (view.connected && !running) || (running && !log.initiator) ||
      (command.type === 'continue' && !view.canContinue) ||
      (command.type === 'resume') !== (log.state === 'waiting')) {
      if (command.type === 'message') command.restore()
      return
    }
    view.busy = true
    view.loading = false
    generation++
    log.notice = ''
    const messageId = 'input_' + crypto.getRandomValues(new Uint32Array(3)).join('_')
    const itemId = 'message:' + messageId
    const previousAnchor = view.anchorId
    if (command.type === 'message') {
      view.follow = true
      view.anchorId = itemId
      log.items.push({ ...command.message, kind: 'message', role: 'user', itemId, turnStartedAt: log.startedAt })
    }
    let steering = false
    try {
      if (log.state === 'idle') await canvases.flushAll()
      if (!current()) return
      const input = buildInput(command, messageId)
      if (running && !input.resume) {
        steering = true
        await steer(id, input)
        if (current()) {
          accepted(command, messageId)
          announce()
        }
        view.busy = false
      } else {
        await run(command, input, messageId)
      }
    } catch (error) {
      view.busy = false
      if (!current()) return
      if (steering && !rejected(error)) {
        view.steerUnconfirmed = true
        return
      }
      if (command.type === 'message') {
        view.anchorId = previousAnchor
        log.items = log.items.filter(item => item.itemId !== itemId)
        command.restore()
      }
      log.notice = errorMessage(error)
      if (!view.error && error instanceof ApiError && error.status === 409) await refresh()
    }
  }

  async function stop() {
    if (!current() || view.error || view.stopping || view.busy || log.state === 'idle' || (log.state === 'running' && !log.initiator)) return
    const connected = view.connected
    view.stopping = true
    try {
      const result = await stopRun(id)
      if (!current()) return
      if (result.cancelled && !connected) {
        freezeTimer()
        log.notice = '已停止'
        announce()
      }
    } catch (error) {
      log.notice = errorMessage(error)
    } finally {
      if (!connected) await refresh()
      view.stopping = false
    }
  }

  function dispose() {
    disposed = true
    stream?.abort()
    canvases.dispose()
  }

  return markRaw({ log, view, canvases, refresh, loadOlder, send, stop, dispose })
}

export type Conversation = ReturnType<typeof createConversation>
