import { markRaw, reactive } from 'vue'
import { steer, stopRun, threadDetail, timelinePage, updateThread, type AgentSchema } from '@/api/agent'
import { streamRun, type RunInput } from '@/api/agent-stream'
import { ApiError } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import { announceChange } from '@/composables/tabChanges'
import { errorMessage } from '@/composables/useRequest'
import { createCanvases } from './canvases'
import { acceptInput, buildInput, type Command } from './input'
import { timelineEvents, type Timeline } from './timeline'

function rejected(error: unknown) {
  return error instanceof ApiError && (error.code === 'SERVICE_UNAVAILABLE' ||
    (error.status !== undefined && error.status >= 400 && error.status < 500 && error.status !== 408))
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
    streaming: new Set(), surfaces: new Map(), stopped: new Map()
  })
  const view = reactive({
    id, title: '', confirmImportantActions: true, changingMode: false, loaded: false, loading: false, older: false, olderError: '', next: null as string | null,
    busy: false, stopping: false, cancelled: false, connected: false, steerUnconfirmed: false, canContinue: false, error: '', top: 0, follow: true, anchorId: ''
  })

  function available() {
    return view.loaded && !view.loading && !view.error && !view.busy && !view.changingMode && !canvases.switching && !view.stopping && (!view.connected || log.state === 'running')
  }

  const controls = {
    get viewer() { return log.state === 'running' && !log.initiator },
    get canSend() { return available() && !this.viewer },
    get canSubmitForm() { return this.canSend && log.state !== 'waiting' },
    get canResume() { return available() && log.state === 'waiting' },
    get canStop() { return available() && log.state !== 'idle' && !this.viewer },
    get canEdit() { return available() && log.state === 'idle' },
    canOpenCanvas(surfaceId: string) { return surfaceId === canvases.panel.editor?.id || this.canEdit },
    get canContinue() { return available() && log.state === 'idle' && view.canContinue }
  }

  const canvases = createCanvases(id, action => { void send({ type: 'action', action }) }, refresh)
  let generation = 0

  function loadSurfaces(detail: AgentSchema<'TimelinePage'>) {
    for (const item of detail.referencedSurfaces ?? []) {
      if (!log.surfaces.has(item.surfaceId)) log.surfaces.set(item.surfaceId, item)
    }
  }

  async function refresh() {
    if (!current()) return
    const streaming = view.connected
    const request = ++generation
    view.loading = true
    try {
      const detail = await threadDetail(id)
      if (!current() || request !== generation) return
      view.confirmImportantActions = detail.confirmImportantActions
      // Keep the live timeline while restoring the editor.
      if (streaming) {
        if (!canvases.directory.size) canvases.restore(detail.canvases, detail.activeCanvas)
        return
      }
      const previousLast = log.items.at(-1)?.itemId
      log.streaming.clear()
      const first = detail.hasMore && !view.error && !view.steerUnconfirmed
        ? log.items.findIndex(item => item.itemId === detail.nextBefore) : -1
      if (first > 0) log.items.splice(first, log.items.length - first, ...detail.timeline)
      else {
        log.surfaces.clear()
        log.items = detail.timeline
        view.next = detail.nextBefore
        view.olderError = ''
      }
      loadSurfaces(detail)
      view.anchorId = ''
      log.startedAt = detail.turnStartedAt ?? undefined
      if (log.startedAt) log.stopped.delete(log.startedAt)
      if (detail.executionState !== 'idle' || detail.timeline.at(-1)?.itemId !== previousLast) view.cancelled = false
      log.state = detail.executionState
      log.pending = detail.pendingInterrupts
      log.initiator = detail.isInitiator
      view.canContinue = detail.canContinue
      canvases.restore(detail.canvases, detail.activeCanvas)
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

  async function changeMode(confirmImportantActions: boolean) {
    if (!controls.canSend || view.confirmImportantActions === confirmImportantActions) return
    view.changingMode = true
    try {
      const updated = await updateThread(id, { confirmImportantActions })
      if (!current()) return
      view.confirmImportantActions = updated.confirmImportantActions
      announce()
    } catch (error) {
      if (current()) log.notice = errorMessage(error)
    } finally {
      view.changingMode = false
    }
  }

  async function loadOlder() {
    if (view.older || !view.next) return
    const before = view.next
    view.older = true
    view.olderError = ''
    try {
      const detail = await timelinePage(id, before)
      if (!current() || before !== view.next) return
      loadSurfaces(detail)
      log.items.unshift(...detail.timeline)
      view.next = detail.nextBefore
    } catch (error) {
      if (current() && before === view.next) view.olderError = errorMessage(error)
    } finally {
      view.older = false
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
          acceptInput(log, command, messageId)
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
          view.cancelled = event.code === 'RUN_CANCELLED'
          log.notice = view.cancelled ? '' : event.message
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
    const allowed = command.type === 'resume' ? controls.canResume
      : command.type === 'continue' ? controls.canContinue
      : command.type === 'action' ? controls.canSubmitForm : controls.canSend
    if (!current() || !allowed) {
      if (command.type === 'message') command.restore()
      return
    }
    view.busy = true
    view.loading = false
    generation++
    log.notice = ''
    view.cancelled = false
    const messageId = 'input_' + crypto.getRandomValues(new Uint32Array(3)).join('_')
    const itemId = 'message:' + messageId
    const previousAnchor = view.anchorId
    if (command.type === 'message') {
      view.follow = true
      view.anchorId = itemId
      log.items.push({ ...command.message, kind: 'message', role: 'user', itemId, turnStartedAt: log.startedAt })
    }

    function restoreMessage() {
      if (command.type !== 'message') return
      view.anchorId = previousAnchor
      log.items = log.items.filter(item => item.itemId !== itemId)
      command.restore()
    }

    let steering = false
    try {
      if (log.state === 'idle' && !await canvases.flush()) {
        view.busy = false
        if (current()) restoreMessage()
        return
      }
      if (!current()) return
      const input = buildInput(command, messageId, canvases)
      if (running && !input.resume) {
        steering = true
        await steer(id, input)
        if (current()) {
          if (command.type === 'action') acceptInput(log, command, messageId)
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
      restoreMessage()
      log.notice = errorMessage(error)
      if (!view.error && error instanceof ApiError && error.status === 409) await refresh()
    }
  }

  async function stop() {
    if (!current() || !controls.canStop) return
    const connected = view.connected
    view.stopping = true
    try {
      const result = await stopRun(id)
      if (!current()) return
      if (result.cancelled && !connected) {
        freezeTimer()
        view.cancelled = true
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

  return markRaw({ log, view, controls, canvases, refresh, changeMode, loadOlder, send, stop, dispose })
}

export type Conversation = ReturnType<typeof createConversation>
