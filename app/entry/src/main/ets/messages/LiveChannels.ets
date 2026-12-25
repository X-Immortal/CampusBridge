import { http, webSocket } from '@kit.NetworkKit'
import { util } from '@kit.ArkTS'
import { BusinessError } from '@kit.BasicServicesKit'
import { apiOrigin } from '../business/Platform'
import { Credential, ServiceError, Services } from '../business/session'
import { Frame, NoticeStream, parseFrame } from './chat'

class Retry {
  private wait: number = 1000
  private timer: number = -1

  later(work: () => void, minimum: number = 0): void {
    clearTimeout(this.timer)
    this.timer = setTimeout(work, Math.max(this.wait, minimum))
    this.wait = Math.min(30000, this.wait * 2)
  }

  reset(): void {
    this.wait = 1000
    clearTimeout(this.timer)
  }
}

interface Signal {
  type: string
  conversationId: number
  typing?: boolean
}

@ObservedV2
export class LiveChannels {
  @Trace connected: boolean = false
  @Trace opened: number = 0
  @Trace latest?: Frame
  private generation: number = 0
  private running: boolean = false
  private socket?: webSocket.WebSocket
  private stream?: http.HttpRequest
  private chatRetry: Retry = new Retry()
  private noticeRetry: Retry = new Retry()
  private chatTimer: number = -1
  private noticeTimer: number = -1
  private api: Services
  private update: (chat: boolean) => void

  constructor(api: Services, update: (chat: boolean) => void) {
    this.api = api
    this.update = update
  }

  start(): void {
    if (this.running || !this.api.tokens.active) return
    this.running = true
    const version = ++this.generation
    this.openSocket(version)
    this.subscribe(version)
  }

  stop(): void {
    this.generation++
    this.running = false
    this.connected = false
    this.latest = undefined
    clearTimeout(this.chatTimer)
    clearTimeout(this.noticeTimer)
    this.chatRetry.reset()
    this.noticeRetry.reset()
    const socket = this.socket
    this.socket = undefined
    const stream = this.stream
    this.stream = undefined
    stream?.destroy()
    socket?.close().catch(() => {})
  }

  private changed(chat: boolean): void {
    if (chat) {
      clearTimeout(this.chatTimer)
      this.chatTimer = setTimeout(() => this.update(true), 140)
    } else {
      clearTimeout(this.noticeTimer)
      this.noticeTimer = setTimeout(() => this.update(false), 140)
    }
  }

  async signal(conversationId: number, typing?: boolean): Promise<void> {
    const socket = this.socket
    if (!this.connected || !socket) return
    const signal: Signal = { type: typing === undefined ? 'PRESENCE' : 'TYPING', conversationId, typing }
    try {
      await socket.send(JSON.stringify(signal))
    } catch (error) {
      if (socket === this.socket) this.lostSocket(socket, this.generation)
    }
  }

  private async openSocket(version: number): Promise<void> {
    if (version !== this.generation) return
    try {
      const ticket = (await this.api.chat.issue()).data.data?.ticket
      if (version !== this.generation) return
      if (!ticket) throw new Error('私信连接票据不可用')
      const socket = webSocket.createWebSocket()
      this.socket = socket
      let since = 0
      socket.on('open', () => {
        if (this.socket !== socket) return
        since = Date.now()
        this.connected = true
        this.opened++
        this.changed(true)
      })
      socket.on('message', (err: BusinessError, data: string | ArrayBuffer) => {
        if (err || socket !== this.socket || typeof data !== 'string') return
        const frame = parseFrame(data)
        if (!frame) return
        this.latest = frame
        if (frame.type === 'MESSAGE') this.changed(true)
      })
      socket.on('close', () => {
        if (this.socket !== socket) return
        if (since && Date.now() - since >= 10000) this.chatRetry.reset()
        this.lostSocket(socket, version)
      })
      socket.on('error', () => this.lostSocket(socket, version))
      const url = apiOrigin.replace(/^http/, 'ws') + '/api/v1/ws/chat?ticket=' + encodeURIComponent(ticket)
      // 同源校验需要保留非默认端口，手动追加 Origin 会产生重复请求头。
      socket.connect(url, { supportOriginPort: true }).catch(() => this.lostSocket(socket, version))
    } catch (error) {
      if (version !== this.generation) return
      if (this.socket) this.lostSocket(this.socket, version)
      else this.chatRetry.later(() => this.openSocket(version), error instanceof ServiceError ? error.retryAfter * 1000 : 0)
    }
  }

  private lostSocket(socket: webSocket.WebSocket, version: number): void {
    if (socket !== this.socket || version !== this.generation) return
    this.socket = undefined
    this.connected = false
    socket.close().catch(() => {})
    this.chatRetry.later(() => this.openSocket(version))
  }

  private async subscribe(version: number): Promise<void> {
    if (version !== this.generation) return
    try {
      const credential = await this.api.tokens.access()
      if (version !== this.generation) return
      const request = http.createHttp()
      this.stream = request
      const decoder = util.TextDecoder.create('utf-8')
      const events = new NoticeStream(() => {
        this.noticeRetry.reset()
        this.changed(false)
      }, () => this.changed(false))
      let ended = false
      let status = 0
      request.on('dataReceive', (bytes: ArrayBuffer) => {
        if (this.stream === request) events.feed(decoder.decodeToString(new Uint8Array(bytes), { stream: true }))
      })
      request.on('dataEnd', () => {
        ended = true
        if (status) this.lostStream(request, version, credential, status)
      })
      request.requestInStream(apiOrigin + '/api/v1/notifications/stream', {
        method: http.RequestMethod.GET,
        header: { 'Accept': 'text/event-stream', 'Authorization': 'Bearer ' + credential.token,
          'X-Trace-Id': util.generateRandomUUID() },
        usingCache: false, connectTimeout: 15000, readTimeout: 65000
      }).then((code: number) => {
        status = code
        if (ended || code !== 200) this.lostStream(request, version, credential, code)
      }).catch(() => this.lostStream(request, version, credential))
    } catch (error) {
      if (version !== this.generation) return
      this.stream?.destroy()
      this.stream = undefined
      this.noticeRetry.later(() => this.subscribe(version))
    }
  }

  private async lostStream(request: http.HttpRequest, version: number, credential: Credential, code: number = 0): Promise<void> {
    if (request !== this.stream || version !== this.generation) return
    this.stream = undefined
    request.destroy()
    if (code === 401) await this.api.tokens.refresh(credential).catch(() => {})
    if (version === this.generation) this.noticeRetry.later(() => this.subscribe(version))
  }
}
