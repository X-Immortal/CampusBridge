import type { StreamPort, StreamSink } from '../../entry/src/main/ets/agent/stream'
import type { RunAgentInput } from '@ag-ui/core'

export function decoder() {
  const utf8 = new TextDecoder('utf-8', { fatal: true })
  return (bytes: Uint8Array, stream: boolean) => utf8.decode(bytes, { stream })
}

export class Wire implements StreamPort {
  inputs: RunAgentInput[] = []
  paths: string[] = []
  destroyed = 0
  serial = 0
  decoder = decoder
  id() { return 'id' + ++this.serial }
  constructor(readonly reply: (input: RunAgentInput, sink: StreamSink) => void) {}
  post(path: string, body: string, token: string, trace: string, sink: StreamSink) {
    const input = JSON.parse(body)
    this.paths.push(path)
    this.inputs.push(input)
    this.reply(input, sink)
    return () => { this.destroyed++ }
  }
}

export function send(sink: StreamSink, events: object[]) {
  const text = events.map(e => 'data: ' + JSON.stringify(e) + '\r\n\r\n').join('')
  for (const byte of new TextEncoder().encode(text)) sink.data(Uint8Array.of(byte).buffer)
  sink.end(200)
}

export const tokens = {
  async access() { return { token: 'sample', session: 1 } },
  async refresh() { return { token: 'fresh', session: 1 } }
}
