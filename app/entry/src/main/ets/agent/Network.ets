import { http } from '@kit.NetworkKit'
import { util } from '@kit.ArkTS'
import { StreamPort, StreamSink } from './stream'

export class Network implements StreamPort {
  private origin: string

  readonly windowId: string

  constructor(origin: string, windowId: string = util.generateRandomUUID()) {
    this.origin = origin
    this.windowId = windowId
  }

  id(): string {
    return util.generateRandomUUID()
  }

  decoder(): (bytes: Uint8Array, stream: boolean) => string {
    const decoder = util.TextDecoder.create('utf-8', { fatal: true })
    return (bytes: Uint8Array, stream: boolean): string => decoder.decodeToString(bytes, { stream: stream })
  }

  post(path: string, body: string, token: string, trace: string, sink: StreamSink): () => void {
    const request = http.createHttp()
    let ended = false
    let status: number | undefined = undefined
    try {
      request.on('dataReceive', (bytes: ArrayBuffer) => sink.data(bytes))
      request.on('dataEnd', () => {
        ended = true
        if (status !== undefined) sink.end(status)
      })
      request.requestInStream(this.origin + path, {
        method: http.RequestMethod.POST,
        header: {
          'Content-Type': 'application/json',
          'Accept': 'text/event-stream',
          'Authorization': 'Bearer ' + token,
          'X-Trace-Id': trace,
          'X-Window-Id': this.windowId
        },
        usingCache: false,
        extraData: body
      }).then((code: number) => {
        status = code
        if (ended) sink.end(code)
      }).catch((error: Error) => sink.fail(error))
    } catch (error) {
      request.destroy()
      throw error as Error
    }
    return () => request.destroy()
  }
}
