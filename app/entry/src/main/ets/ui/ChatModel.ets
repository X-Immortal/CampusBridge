import { common } from '@kit.AbilityKit'
import { util } from '@kit.ArkTS'
import { AGenUI, ISurfaceManagerListener, Surface, SurfaceManager } from '@agenui/agenui'
import { Conversation } from '../agent/conversation'
import { Network } from '../agent/Network'
import { Projection } from '../agent/projection'
import { sample } from '../agent/sample'
import { services } from '../business/Platform'
import { registerTaskCard } from './TaskCard'

@ObservedV2
export class Line {
  @Trace content: string = ''

  readonly id: string
  readonly role: string
  readonly instance: number

  constructor(id: string, role: string, instance: number = 0) {
    this.id = id
    this.role = role
    this.instance = instance
  }
}

@ObservedV2
export class ChatModel implements Projection {
  @Trace lines: Line[] = []
  @Trace busy: boolean = false
  @Trace notice: string = ''
  private byId: Map<string, Line> = new Map()
  private manager?: SurfaceManager
  private conversation?: Conversation

  open(context: common.UIAbilityContext, origin: string = '', threadId: string = ''): void {
    const manager = new SurfaceManager(context)
    this.manager = manager
    registerTaskCard()
    const listener: ISurfaceManagerListener = {
      onReceiveActionEvent: (event: string) => {
        if (this.conversation && !this.busy) this.perform(this.conversation.action(event))
      },
      onError: (_surface: Surface | null, code: number, message: string) => this.error(code + ' ' + message)
    }
    manager.addListener(listener)
    const network = new Network(origin)
    if (origin && threadId) {
      const api = services(origin)
      this.conversation = new Conversation(threadId, network, api, this)
      this.perform(api.assistant.thread(threadId).then(thread => this.conversation?.restore(thread)))
    } else {
      this.conversation = sample(network,
        (value: string) => util.TextEncoder.create().encodeInto(value).buffer as ArrayBuffer, this)
      this.send('附近有什么互助任务？')
    }
  }

  text(id: string, role: string, content: string): void {
    let line = this.byId.get(id)
    if (!line) {
      line = new Line(id, role)
      this.byId.set(id, line)
      this.lines.push(line)
    }
    line.content = content
  }

  surface(id: string, operations: string[]): void {
    const manager = this.manager
    if (!manager) return
    manager.beginTextStream()
    try {
      operations.forEach((op: string) => manager.receiveTextChunk(op))
    } finally {
      manager.endTextStream()
    }
    if (!this.byId.has(id)) {
      const line = new Line(id, 'surface', manager.getInstanceId())
      this.byId.set(id, line)
      this.lines.push(line)
    }
  }

  remove(id: string, operation: string): void {
    this.manager?.receiveTextChunk(operation)
    const index = this.lines.findIndex((line: Line) => line.id === id)
    if (index >= 0) this.lines.splice(index, 1)
    this.byId.delete(id)
  }

  error(message: string): void {
    this.notice = message
  }

  send(text: string): void {
    if (!this.busy && this.conversation && text.trim()) this.perform(this.conversation.send(text))
  }

  cancel(): void {
    this.conversation?.cancel().catch((error: Error) => this.error(error.message))
  }

  close(): void {
    this.conversation?.dispose().catch((error: Error) => this.error(error.message))
    this.manager?.destroy()
    AGenUI.unRegisterComponent('TaskCard')
    this.manager = undefined
  }

  private perform(work: Promise<void>): void {
    this.busy = true
    this.notice = ''
    work.catch((error: Error) => this.error(error.message)).finally(() => {
      this.busy = false
    })
  }
}
