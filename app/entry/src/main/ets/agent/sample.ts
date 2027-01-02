import { catalogId, type Projection } from './projection'
import { Conversation } from './conversation'
import type { StreamPort } from './stream'
import type { RunAgentInput } from '@ag-ui/core'

const taskId = '01950000-0000-7010-8000-000000000007'

export function sample(port: StreamPort, encode: (value: string) => ArrayBuffer, view: Projection): Conversation {
  const local: StreamPort = {
    id: () => port.id(),
    decoder: () => port.decoder(),
    post(path, body, token, trace, sink) {
      const input: RunAgentInput = JSON.parse(body)
      const { runId, threadId } = input
      const messageId = 'answer_' + runId
      const surfaceId = 'task_' + runId
      const reply = input.forwardedProps?.userAction
      const events: object[] = [
        { type: 'RUN_STARTED', threadId, runId },
        { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
        ...['**校园互助**\n\n', reply ? '已收到卡片操作。' : '有一项任务可供查看。'].map(delta =>
          ({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta })),
        { type: 'TEXT_MESSAGE_END', messageId }
      ]
      if (!reply) events.push({
        type: 'ACTIVITY_SNAPSHOT', messageId: surfaceId, activityType: 'a2ui-surface',
        content: { a2ui_operations: [
          { version: 'v0.9', createSurface: { surfaceId, catalogId } },
          { version: 'v0.9', updateComponents: { surfaceId, components: [
            { id: 'root', component: 'Column', children: ['task', 'ask'] },
            { id: 'task', component: 'TaskCard', taskId, title: { path: '/title' } },
            { id: 'ask', component: 'Button', child: 'label',
              action: { event: { name: 'askTask', context: { taskId } } } },
            { id: 'label', component: 'Text', text: '了解任务' }
          ] } },
          { version: 'v0.9', updateDataModel: { surfaceId, path: '', value: { title: '帮忙归还图书' } } }
        ] }
      })
      events.push({ type: 'RUN_FINISHED', threadId, runId, outcome: { type: 'success' } })
      const timer = setInterval(() => {
        sink.data(encode('data: ' + JSON.stringify(events.shift()) + '\n\n'))
        if (!events.length) sink.end(200)
      }, 140)
      return () => clearInterval(timer)
    }
  }
  const access = async () => ({ token: '', session: 0 })
  return new Conversation('sample', local, { tokens: { access, refresh: access }, async cancel() {} }, view)
}
