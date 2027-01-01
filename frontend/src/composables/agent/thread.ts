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
  | { type: 'message'; message: Message; accepted: () => void }
  | { type: 'action'; action: Action }
  | { type: 'continue' }
  | { type: 'resume'; interrupt: Pending; payload: AgentSchema<'Answer'> }

function localReply(command: Command, id: string): TimelineItem | undefined {
  if (command.type === 'message') return { ...command.message, kind: 'message', role: 'user', itemId: 'message:' + id }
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
    streaming: new Set(), building: new Set()
  })
  const view = reactive({
    id, title: '', loaded: false, loading: false, older: false, next: null as string | null,
    busy: false, stopping: false, connected: false, canContinue: false, error: '', top: 0, follow: true
  })
  const canvases = createCanvases(id, action => { void send({ type: 'action', action }) }, () => { void refresh() })
  let generation = 0

  async function refresh(checkControl = false) {
    if (!current() || (view.connected && !checkControl)) return
    const request = ++generation
    view.loading = true
    try {
      const detail = await threadDetail(id)
      if (!current() || request !== generation) return
      if (view.connected) {
        // 追加冲突时先核对执行权。仍由本窗口执行时保留尚未写入历史的输出。
        if (detail.executionState === 'running' && detail.isInitiator) return
        stream?.abort()
        stream = undefined
        view.connected = false
        log.streaming.clear()
      }
      log.building.clear()
      const first = detail.hasMore ? log.items.findIndex(item => item.itemId === detail.nextBefore) : -1
      if (first > 0) log.items.splice(first, log.items.length - first, ...detail.timeline)
      else {
        log.items = detail.timeline
        view.next = detail.nextBefore
      }
      log.state = detail.executionState
      log.pending = detail.pendingInterrupts
      log.initiator = detail.isInitiator
      view.canContinue = detail.canContinue
      detail.canvases.forEach(snapshot => canvases.load(snapshot))
      view.title = detail.title ?? ''
      directory.loaded(detail)
      view.loaded = true
      view.error = ''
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
    const item = localReply(command, messageId)
    if (item && !log.items.some(row => row.itemId === item.itemId)) log.items.push(item)
    if (item?.kind === 'form_reply' && item.questionId) {
      const question = log.items.find(row => row.kind === 'question' && row.question.questionId === item.questionId)
      if (question?.kind === 'question') {
        question.status = 'answered'
        question.replyId = item.itemId
      }
    }
    if (command.type === 'message') command.accepted()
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

  async function run(command: Command, input: RunInput, messageId: string) {
    const connection = new AbortController()
    stream = connection
    view.connected = true
    let started = false
    let terminal = false
    let renew = false
    const token = session.accessToken
    const events = timelineEvents(log, canvases)
    try {
      await streamRun(id, input, {
        ...events,
        onRunStartedEvent() {
          started = true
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
          terminal = true
          return events.onRunFinishedEvent?.(result)
        },
        onRunErrorEvent({ event }) {
          terminal = true
          log.state = 'idle'
          log.initiator = false
          log.pending = []
          renew = event.code === 'AUTHENTICATION_REQUIRED'
          log.notice = event.code === 'RUN_CANCELLED' ? '已停止' : event.message
        }
      }, connection.signal)
    } catch (error) {
      if (error instanceof ApiError) log.notice = error.message
    } finally {
      if (current() && stream === connection) {
        stream = undefined
        view.connected = false
        log.streaming.clear()
        if (!started) view.busy = false
        if (!terminal && !log.notice) log.notice = '连接已中断，请核对会话记录后再操作'
        if (started) announce()
        if (renew) await session.renewSession(version, token).catch(() => {})
        await refresh()
      }
    }
  }

  async function send(command: Command) {
    if (!current() || view.busy || view.stopping || !view.loaded || view.error) return
    const running = log.state === 'running'
    if (view.connected && !running) return
    if (running && !log.initiator) return
    if (command.type === 'continue' && !view.canContinue) return
    if ((command.type === 'resume') !== (log.state === 'waiting')) return
    view.busy = true
    view.loading = false
    generation++
    log.notice = ''
    const messageId = 'input_' + crypto.getRandomValues(new Uint32Array(3)).join('_')
    try {
      if (log.state === 'idle') await canvases.flushAll()
      if (!current()) return
      const input = buildInput(command, messageId)
      if (running && !input.resume) {
        const result = await steer(id, input)
        if (current()) {
          accepted(command, result.messageId)
          announce()
        }
        view.busy = false
      } else {
        await run(command, input, messageId)
      }
    } catch (error) {
      view.busy = false
      if (!current()) return
      log.notice = errorMessage(error)
      if (error instanceof ApiError && error.status === 409) await refresh(true)
    }
  }

  async function stop() {
    if (!current() || view.stopping || view.busy || log.state === 'idle' || (log.state === 'running' && !log.initiator)) return
    view.stopping = true
    try {
      const result = await stopRun(id)
      if (!current()) return
      if (result.cancelled) {
        log.notice = '已停止'
        announce()
      }
      await refresh()
    } catch (error) {
      log.notice = errorMessage(error)
      await refresh()
    } finally {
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
