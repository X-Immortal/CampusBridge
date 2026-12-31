import { EventType, type BaseEvent, type RunAgentInput, type RunErrorEvent } from '@ag-ui/core'
import { createParser } from 'eventsource-parser'
import { Observable } from 'rxjs'
import { ServiceError, type Credential } from '../business/session'

export interface StreamPort {
  id(): string
  decoder(): (bytes: Uint8Array, stream: boolean) => string
  post(path: string, body: string, token: string, trace: string, sink: StreamSink): () => void
}

export interface StreamSink {
  data(bytes: ArrayBuffer): void
  end(status: number): void
  fail(error: Error): void
}

export interface Session {
  access(): Promise<Credential>
  refresh(failed: Credential): Promise<Credential>
}

// requestInStream 的状态码可能晚于首个数据分片。仅缓存非 SSE 的 JSON 错误信封。
function response(port: StreamPort, next: (event: BaseEvent) => void) {
  const decode = port.decoder()
  let json: string | undefined
  let started = false
  let finished = false
  const parser = createParser({
    onError(error) { throw error },
    onEvent({ data }) {
      const event: BaseEvent = JSON.parse(data)
      if (event.type === EventType.RUN_ERROR) {
        const failure = event as RunErrorEvent
        throw new ServiceError(200, failure.code ?? 'RUN_ERROR', failure.message)
      }
      finished = event.type === EventType.RUN_FINISHED
      next(event)
    }
  })
  function feed(text: string) {
    if (!started && text.trim()) {
      started = true
      if (text.trimStart().startsWith('{')) json = ''
    }
    if (json === undefined) parser.feed(text)
    else json += text
  }
  return {
    data(bytes: ArrayBuffer) { feed(decode(new Uint8Array(bytes), true)) },
    end(status: number) {
      feed(decode(new Uint8Array(), false))
      if (status !== 200 || json !== undefined) {
        const error = json ? JSON.parse(json) : {}
        throw new ServiceError(status, error.code ?? 'HTTP_ERROR', error.message ?? '流式请求失败')
      }
      if (!finished) throw new Error('连接在 RUN_FINISHED 前断开')
    }
  }
}

export function stream(input: RunAgentInput, port: StreamPort, session: Session): Observable<BaseEvent> {
  return new Observable(subscriber => {
    let destroy: (() => void) | undefined
    let delivered = false
    const path = '/api/agent/v1/threads/' + encodeURIComponent(input.threadId) + '/runs/stream'
    const body = JSON.stringify(input)

    function connect(credential: Credential, retry: boolean) {
      if (subscriber.closed) return
      let settled = false
      const reader = response(port, event => {
        delivered = true
        subscriber.next(event)
      })
      function fail(error: unknown) {
        if (settled || subscriber.closed) return
        settled = true
        destroy?.()
        destroy = undefined
        if (!retry && error instanceof ServiceError && error.code === 'AUTHENTICATION_REQUIRED' &&
            (error.status === 401 || error.status === 200)) {
          session.refresh(credential).then(fresh => {
            // 仅流建立前的 401 可以重试。RUN_ERROR 即使是首个事件也已结束本轮执行。
            if (delivered || error.status !== 401) throw error
            return connect(fresh, true)
          }).catch(reason => subscriber.error(reason))
        } else subscriber.error(error)
      }
      const close = port.post(path, body, credential.token, port.id(), {
        data(bytes) {
          if (settled || subscriber.closed) return
          try { reader.data(bytes) } catch (error) { fail(error) }
        },
        end(status) {
          if (settled || subscriber.closed) return
          try {
            reader.end(status)
            settled = true
            subscriber.complete()
          } catch (error) { fail(error) }
        },
        fail
      })
      if (settled || subscriber.closed) close()
      else destroy = close
    }

    session.access().then(credential => connect(credential, false)).catch(error => subscriber.error(error))
    return () => destroy?.()
  })
}
