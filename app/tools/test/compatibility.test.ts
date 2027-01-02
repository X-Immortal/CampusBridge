import test from 'node:test'
import assert from 'node:assert/strict'
import { runInNewContext } from 'node:vm'
import { buildSync } from 'esbuild'
import { isUuid } from '../../entry/src/main/ets/business/uuid'

test('本地 HAR 的 JS 入口在缺少 Web 和 Node 全局对象时仍能执行示例对话', async () => {
  const alias = Object.fromEntries(['@ag-ui/core', '@ag-ui/client', 'rxjs', 'eventsource-parser']
    .map(name => [name, '../entry/oh_modules/' + name + '/index.js']))
  const { outputFiles } = buildSync({
    entryPoints: ['../entry/src/main/ets/agent/sample.ts'], alias,
    format: 'iife', globalName: 'example', platform: 'neutral', bundle: true, write: false
  })
  const runtime = { setInterval, clearInterval, setTimeout, clearTimeout }
  const sample = runInNewContext(outputFiles[0].text + '\nexample.sample', runtime, {
    contextCodeGeneration: { strings: false, wasm: false }
  })
  let serial = 0
  const lines: string[] = []
  const operations: string[] = []
  const dialog = sample({
    id: () => 'm' + ++serial,
    decoder() {
      const decoder = new TextDecoder()
      return (bytes: Uint8Array, stream: boolean) => decoder.decode(bytes, { stream })
    }
  }, (value: string) => new TextEncoder().encode(value).buffer, {
    text(id: string, role: string, text: string) { lines.push(text) },
    surface(id: string, ops: string[]) {
      operations.push(...ops)
      lines.push(id + ':' + ops.length)
    },
    error(message: string) { lines.push(message) }
  })
  await dialog.send('任务')
  await dialog.dispose()
  const components = JSON.parse(operations[1]).updateComponents.components
  const card = components.find((item: { component: string }) => item.component === 'TaskCard')
  const button = components.find((item: { component: string }) => item.component === 'Button')
  assert.ok(isUuid(card.taskId))
  assert.equal(button.action.event.context.taskId, card.taskId)
  assert.deepEqual(lines, ['任务', '**校园互助**\n\n', '**校园互助**\n\n有一项任务可供查看。', 'task_m1:3'])
})
