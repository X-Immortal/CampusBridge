import assert from 'node:assert/strict'
import { createServer, type ServerResponse } from 'node:http'
import { once } from 'node:events'
import { referenceParts } from '../../src/composables/agent/references'
import { taskDetail } from '../fixtures'
import type { Route } from 'playwright'
import { api, catalog, detail, message, respond, setup, stream, thread, threadId, url } from './agentFixture'
import { browserTest, button, image, result, token } from './fixture'
import type { AgentSchema, Canvas, TimelineItem } from '@/api/agent'

const header = (route: Route) => route.request().headers()['x-window-id']

function canvas(location: string, revision: number, open = true, surfaceId = 'draft'): Canvas {
  return { surfaceId, title: '代取任务', summary: '填写地点和报酬。', revision, open, operations: [
    { version: 'v0.9.1', createSurface: { surfaceId, catalogId: catalog.catalogId, sendDataModel: true } },
    { version: 'v0.9.1', updateComponents: { surfaceId, components: [
      { id: 'root', component: 'TextField', label: '地点', value: { path: '/fields/location' } }
    ] } },
    { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value: { fields: { location, rewardAmount: 10 } } } }
  ] }
}

browserTest('单独更新画布时可以展开用时，刷新后仍显示一次操作和最新画布', async page => {
  const state = detail({ canvases: [canvas('东门', 1)] })
  await setup(page, state)
  await page.route(stream, route => {
    const run = { threadId, runId: route.request().postDataJSON().runId }
    const turnStartedAt = new Date().toISOString()
    const toolCallId = 'patch'
    const content = '地点已修改。'
    const editor = canvas('北门', 2)
    state.canvases = [editor]
    state.timeline = [
      { kind: 'message', role: 'user', itemId: 'message:user', content: '换到北门', turnStartedAt },
      { kind: 'tool_call', name: 'update_canvas', itemId: 'call:patch', arguments: {}, toolCallId, turnStartedAt },
      { kind: 'tool_result', status: 'success', content: '{}', itemId: 'result:patch', toolCallId, turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:answer', content, turnStartedAt, durationMs: 7100 }
    ]
    const events = [
      { type: 'RUN_STARTED', ...run, metadata: { turnStartedAt } },
      { type: 'TOOL_CALL_START', toolCallId, toolCallName: 'update_canvas' },
      { type: 'TOOL_CALL_ARGS', toolCallId, delta: '{"surface_id":"draft","revision":1,"data_path":"/fields/location","value":"北门"}' },
      { type: 'TOOL_CALL_END', toolCallId },
      { type: 'ACTIVITY_SNAPSHOT', messageId: 'draft', activityType: 'a2ui-surface', content: {
        surfaceId: 'draft', presentation: 'canvas', title: editor.title, summary: editor.summary, revision: 2, open: true, baseRevision: 1, a2ui_operations: editor.operations.slice(-1)
      } },
      { type: 'TOOL_CALL_RESULT', role: 'tool', toolCallId, messageId: 'patch', content: '{}', metadata: { status: 'success' } },
      { type: 'TEXT_MESSAGE_START', messageId: 'answer', role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'answer', delta: content },
      { type: 'TEXT_MESSAGE_END', messageId: 'answer' },
      { type: 'RUN_FINISHED', ...run, metadata: { finalAnswerId: 'answer', durationMs: 7100 } }
    ]
    return route.fulfill({ contentType: 'text/event-stream', body: events.map(e => 'data: ' + JSON.stringify(e) + '\n\n').join('') })
  })
  await page.goto(url)
  await message(page).fill('换到北门')
  await button(page, '发送').click()
  for (const reload of [false, true]) {
    if (reload) await page.reload()
    await page.getByText('地点已修改。').waitFor()
    const timer = button(page, '已工作 7 秒')
    const receipt = page.getByText('已更新编辑区', { exact: true })
    assert.equal(await receipt.count(), 0)
    await timer.click()
    await receipt.waitFor()
    assert.equal(await page.locator('.tool-step').count(), 1)
    assert.equal(await page.locator('.canvas input[type=text]').last().inputValue(), '北门')
    await timer.click()
    await receipt.waitFor({ state: 'hidden' })
  }
})

browserTest('助手切换同版本画布，单独改名时保留内容，下一轮只发送当前画布', async page => {
  const draft = canvas('东门', 1)
  const second = { ...canvas('西门', 2, true, 'second'), title: '送件安排', summary: '填写送达地点。' }
  const closed = { ...canvas('南门', 3, false, 'old'), title: '苏州校区图书馆代取资料并送至学生宿舍楼的旧草稿', summary: '已归档的取件地点。' }
  await setup(page, detail({ canvases: [draft, { ...second, open: false }, closed] }))
  const snapshot = ({ operations, ...info }: Canvas, baseRevision?: number) => ({
    type: 'ACTIVITY_SNAPSHOT', messageId: info.surfaceId, activityType: 'a2ui-surface',
    content: { ...info, presentation: 'canvas', baseRevision, a2ui_operations: baseRevision ? [] : operations }
  })
  const events = [
    snapshot(second), snapshot(draft), snapshot({ ...draft, revision: 2, title: '搬书任务', summary: '搬运图书。' }, 1),
    snapshot({ ...closed, open: true })
  ]
  const contexts: unknown[] = []
  await page.route(stream, route => {
    contexts.push(route.request().postDataJSON().forwardedProps.canvasRevisions)
    return respond(route, [events.shift()!])
  })
  await page.goto(url)
  const panel = page.locator('.canvas')
  const input = panel.locator('input[type=text]')
  await button(page, '收起编辑区').click()
  for (const [request, title, value] of [
    ['打开送件安排', second.title, '西门'], ['切回代取任务', draft.title, '东门'],
    ['改成搬书任务', '搬书任务', '东门'], ['重开旧草稿', closed.title, '南门']
  ]) {
    await message(page).fill(request)
    await button(page, '发送').click()
    await panel.getByText(title, { exact: true }).waitFor()
    assert.equal(await input.inputValue(), value)
  }
  assert.deepEqual(contexts, [{ draft: 1 }, { second: 2 }, { draft: 1 }, { draft: 2 }])
  await page.setViewportSize({ width: 320, height: 740 })
  await page.locator('.el-drawer .canvas').waitFor()
  assert.ok(await panel.locator('header').evaluate(el => el.scrollWidth <= el.clientWidth))
  await button(panel, '收起编辑区').click()
  await button(page, '画布列表').click()
  const list = page.locator('.floating')
  await list.getByText('搬运图书。').waitFor()
  const current = list.locator('[aria-current=true]')
  assert.ok((await current.textContent())?.includes(closed.title))
  await current.click()
  await input.waitFor()
  assert.equal(await input.inputValue(), '南门')
})

browserTest('从浮动列表切换前保存编辑，另一窗口同步画布切换和返回列表', async page => {
  const draft = canvas('东门', 1)
  const second = { ...canvas('西门', 2, false, 'second'), title: '送件安排', summary: '填写送达地点。' }
  const state = detail({ canvases: [draft, second] })
  const changes: AgentSchema<'CanvasChange'>[] = []
  await setup(page, state)
  await page.context().route(thread + '/canvases/*', route => {
    const change = route.request().postDataJSON()
    changes.push(change)
    const target = state.canvases.find(item => route.request().url().endsWith('/' + item.surfaceId))!
    if (change.data) Object.assign(target, canvas(change.data.fields.location, change.revision + 1))
    if (change.open !== undefined) for (const item of state.canvases) item.open = change.open && item === target
    return result(route, target)
  })
  const other = await page.context().newPage()
  await Promise.all([page.goto(url), other.goto(url)])
  const input = page.locator('.canvas input[type=text]')
  await other.locator('.canvas header').getByText(draft.title).waitFor()
  await input.fill('北门')
  await button(page, '画布列表').click()
  await page.getByText(second.summary).click()
  await page.locator('.canvas').getByText(second.title).waitFor()
  assert.equal(await input.inputValue(), '西门')
  await other.locator('.canvas').getByText(second.title).waitFor()
  await button(page, '返回画布列表').click()
  await other.locator('.canvas header').getByText('会话画布').waitFor()
  await button(page, '收起编辑区').click()
  await button(page, '编辑区').click()
  await page.locator('.canvas').getByText(draft.title).click()
  await page.locator('.canvas header').getByText(draft.title).waitFor()
  assert.equal(await input.inputValue(), '北门')
  assert.deepEqual(changes, [
    { revision: 1, data: { fields: { location: '北门', rewardAmount: 10 } } },
    { revision: 2, open: true }, { revision: 2, open: false }, { revision: 2, open: true }
  ])
  await other.locator('.canvas header').getByText(draft.title).waitFor()
  assert.equal(await other.locator('.canvas input[type=text]').inputValue(), '北门')
})

browserTest('画布保存失败时中止返回和切换，保留输入供用户重试', async page => {
  const draft = canvas('东门', 1)
  const second = { ...canvas('西门', 2, false, 'second'), title: '送件安排' }
  await setup(page, detail({ canvases: [draft, second] }))
  const changes: AgentSchema<'CanvasChange'>[] = []
  await page.route(thread + '/canvases/*', route => {
    changes.push(route.request().postDataJSON())
    return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '写入失败' } })
  })
  await page.goto(url)
  const panel = page.locator('.canvas')
  const input = panel.locator('input[type=text]')
  await input.fill('北门')
  await button(panel, '返回画布列表').click()
  await panel.getByText('保存失败，请重试').waitFor()
  await button(page, '画布列表').click()
  await page.locator('.floating').getByText(second.title).click()
  await panel.getByText('保存失败，请重试').waitFor()
  assert.equal(await input.inputValue(), '北门')
  assert.ok(changes.length > 0 && changes.every(change => change.data && change.open === undefined))
})

browserTest('拖动编辑区左边缘调整并记住宽度，双击恢复默认宽度', async page => {
  await setup(page, detail({ canvases: [canvas('东门', 1)] }))
  await page.goto(url)
  const handle = page.getByRole('separator', { name: '调整编辑区宽度' })
  const editor = page.locator('.side-editor')
  const width = () => editor.evaluate(el => el.clientWidth)
  await handle.hover()
  const initial = await width()
  const box = (await handle.boundingBox())!
  await page.mouse.down()
  await page.mouse.move(box.x + box.width / 2 - 80, box.y + box.height / 2)
  await page.mouse.up()
  assert.equal(await width(), initial + 80)
  await page.reload()
  await handle.waitFor()
  assert.equal(await width(), initial + 80)
  await handle.dblclick()
  assert.equal(await width(), initial)
  await handle.press('End')
  assert.ok(await page.locator('.conversation').evaluate(el => el.clientWidth >= 400))
  await button(page, '收起编辑区').click()
  await handle.waitFor({ state: 'hidden' })
})

browserTest('编辑区收起后先保存再发送，修订冲突保留编辑和输入，返回列表后不再随消息发送', async page => {
  const state = detail({ canvases: [canvas('东门', 1)] })
  await setup(page, state)
  const saves: AgentSchema<'CanvasChange'>[] = []
  const runs: AgentSchema<'StreamInput'>[] = []
  await page.route(thread + '/canvases/draft', route => {
    if (route.request().method() === 'GET') return result(route, state.canvases[0])
    const change = route.request().postDataJSON()
    saves.push(change)
    if (saves.length === 1) {
      state.canvases = [canvas('南门', 2)]
      return route.fulfill({ status: 409, json: { code: 'BUSINESS_CONFLICT', message: '编辑内容已更新' } })
    }
    state.canvases = [canvas(change.data?.fields.location ?? '北门', change.revision + (change.data ? 1 : 0), change.open)]
    return result(route, state.canvases[0])
  })
  await page.route(stream, route => {
    runs.push(route.request().postDataJSON())
    return respond(route)
  })
  await page.goto(url)
  const location = page.locator('.canvas input[type=text]').last()
  await location.fill('北门')
  await button(page, '收起编辑区').click()
  await message(page).fill('报酬再加五块')
  await button(page, '发送').click()
  await page.getByText('编辑内容已更新', { exact: true }).waitFor()
  assert.equal(runs.length, 0)
  assert.equal(await message(page).textContent(), '报酬再加五块')
  await button(page, '编辑区').click()
  await button(page, '保留我的编辑').waitFor()
  await page.getByText('查看最新版本').click()
  assert.equal(await page.locator('.canvas details input[type=text]').inputValue(), '南门')
  assert.equal(await location.inputValue(), '北门')
  await button(page, '保留我的编辑').click()
  await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
  assert.equal(saves[1].revision, 2)
  assert.deepEqual(runs[0].forwardedProps?.canvasRevisions, { draft: 3 })
  assert.deepEqual(runs[0].forwardedProps?.a2uiClientDataModel?.surfaces, { draft: { fields: { location: '北门', rewardAmount: 10 } } })
  await button(page, '返回画布列表').click()
  await page.locator('.canvas').getByText('会话画布', { exact: true }).waitFor()
  assert.equal(await page.locator('.canvas [aria-current=true]').count(), 0)
  await message(page).fill('再试一次')
  await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
  assert.equal(runs[1].forwardedProps?.canvasRevisions, undefined)
  assert.equal(runs[1].forwardedProps?.a2uiClientDataModel, undefined)
})

browserTest('窗口按发起权追加，冲突保留输入，另一窗口逐项答复、审批并取得控制权', async page => {
  const state = detail({ executionState: 'running' })
  await setup(page, state)
  let owner = ''
  const requests: AgentSchema<'StreamInput'>[] = []
  await page.context().route(thread + '?*', route => {
    owner ||= header(route)
    return result(route, { ...state, isInitiator: state.executionState === 'running' && header(route) === owner })
  })
  await page.goto(url)
  await button(page, '停止').waitFor()
  const other = await page.context().newPage()
  await other.goto(url)
  await other.getByText('其他窗口正在执行').waitFor()
  assert.ok(await message(other).isEditable())
  await message(other).fill('先留在本地')
  assert.ok(await button(other, '发送').isDisabled())
  await message(other).press('Enter')
  assert.equal(await message(other).textContent(), '先留在本地')
  await message(other).fill('')
  assert.equal(await button(other, '停止').count(), 0)
  const first = owner
  const question = { questionId: 'q1', createdAt: '', questions: [
    { id: 'place', prompt: '送到哪里？', multiple: false, allowFreeText: true }
  ] }
  const approval = { actionName: 'publish_task', actionTitle: '发布任务', toolCallId: 'call', summary: { title: '代取快递' }, riskSummary: '将冻结 10 积分' }
  await page.route(thread + '/steer', route => {
    state.executionState = 'waiting'
    state.pendingInterrupts = [
      { interruptId: 'ask', reason: 'ask_user', message: '', question },
      { interruptId: 'publish', reason: 'tool_approval', message: '', approval }
    ]
    return route.fulfill({ status: 409, json: { code: 'INTERRUPT_PENDING', message: '等待答复' } })
  })
  await message(page).fill('还需要纸袋')
  await button(page, '发送').click()
  await button(page, '停止全部等待').waitFor()
  assert.equal(await page.getByText('等待确认', { exact: true }).count(), 0)
  assert.equal(await message(page).textContent(), '还需要纸袋')
  await message(page).fill('等确认后再发')
  await message(page).press('Enter')
  assert.equal(await message(page).textContent(), '等确认后再发')
  await other.route(stream, route => {
    requests.push(route.request().postDataJSON())
    owner = header(route)
    state.pendingInterrupts.shift()
    if (!state.pendingInterrupts.length) {
      state.executionState = 'running'
      return respond(route, [], false)
    }
    return respond(route, [{ type: 'RUN_FINISHED', threadId, runId: requests[0].runId,
      outcome: { type: 'interrupt', interrupts: [{ id: 'publish', reason: 'tool_approval', metadata: approval }] } }], false)
  })
  await button(other, '重新加载').click()
  await other.getByRole('textbox', { name: '送到哪里？' }).fill('北门')
  await button(other.locator('.question'), '发送').click()
  await other.getByRole('textbox', { name: '送到哪里？' }).waitFor({ state: 'hidden' })
  await button(other, '同意').click()
  await other.getByText('连接已中断').waitFor()
  await button(other, '重新加载').click()
  await other.getByText('连接已中断').waitFor({ state: 'hidden' })
  await button(other, '停止').waitFor()
  assert.notEqual(owner, first)
  assert.deepEqual(requests.map(r => r.resume), [
    [{ interruptId: 'ask', status: 'resolved', payload: { place: '北门' } }],
    [{ interruptId: 'publish', status: 'resolved', payload: { type: 'approve' } }]
  ])
  assert.ok(requests.every(r => !r.messages.length && !('forwardedProps' in r)))
  await other.route(thread + '/stop', route => {
    state.executionState = 'idle'
    state.canContinue = true
    return result(route, { cancelled: true })
  })
  await button(other, '停止').click()
  await other.getByText('已停止', { exact: true }).waitFor()
  await button(other, '继续').waitFor()
})

browserTest('停止请求到达时会话已空闲，按最新详情恢复主按钮', async page => {
  const state = detail({ executionState: 'running', isInitiator: true })
  await setup(page, state)
  await page.route(thread + '/stop', route => {
    state.executionState = 'idle'
    state.isInitiator = false
    return result(route, { cancelled: false })
  })
  await page.goto(url)
  await button(page, '停止').click()
  await button(page, '发送').waitFor()
  assert.ok(await button(page, '发送').isDisabled())
  assert.equal(await button(page, '继续').count(), 0)
  assert.equal(await page.getByText('已停止', { exact: true }).count(), 0)
})

browserTest('流建立前共用登录续期，断流只核对历史，图文及追加输入不重复', async page => {
  const state = detail()
  await setup(page, state)
  let runs = 0
  const history: TimelineItem[] = []
  const sent: string[] = []
  await page.route('**/api/v1/auth/refresh', route => result(route, { accessToken: runs ? token + '2' : token }))
  await page.route(stream, route => {
    const request = route.request()
    sent.push(request.headers().authorization)
    if (++runs === 1) return route.fulfill({ status: 401, json: { message: '令牌过期' } })
    const { content } = request.postDataJSON().messages[0]
    history.push({ kind: 'message', itemId: 'message:saved', content, role: 'user' })
    state.timeline = [...history]
    state.executionState = 'running'
    state.isInitiator = true
    return respond(route, [], false)
  })
  await page.goto(url)
  await page.locator('.composer input[type=file]').setInputFiles({ name: 'photo.png', mimeType: 'image/png', buffer: image })
  await message(page).fill('送到这里')
  await button(page, '发送').click()
  await page.getByText('连接已中断').waitFor()
  assert.equal(await message(page).textContent(), '')
  await button(page, '重新加载').click()
  await page.getByText('连接已中断').waitFor({ state: 'hidden' })
  assert.equal(await page.locator('article.user').count(), 1)
  assert.deepEqual(sent, ['Bearer ' + token, 'Bearer ' + token + '2'])
  assert.deepEqual(history[0].kind === 'message' && history[0].content, [
    { type: 'text', text: '送到这里' }, { type: 'image', source: { type: 'data', mimeType: 'image/png', value: image.toString('base64') } }
  ])
  await page.route(thread + '/steer', route => {
    state.timeline.push({ kind: 'message', itemId: 'message:added', content: '下课后', role: 'user' })
    return result(route, { messageId: 'added' })
  })
  await message(page).fill('下课后')
  await button(page, '发送').click()
  await page.locator('article').getByText('下课后').waitFor()
  await button(page, '停止').waitFor()
  assert.equal(await message(page).textContent(), '')
  state.executionState = 'idle'
  state.canContinue = true
  await button(page, '重新加载').click()
  await button(page, '继续').waitFor()
  assert.equal(await page.locator('article').count(), 2)
  assert.equal(runs, 2)
})

browserTest('首条消息立即显示，正常结束只用流式回复和工具状态更新对话', async page => {
  const state = detail({ title: null })
  let release!: () => void
  const created = new Promise<void>(resolve => { release = resolve })
  let reads = 0
  await setup(page, state)
  await page.route(thread + '?*', route => {
    reads++
    return result(route, state)
  })
  await page.route(api + '/threads', async route => {
    await created
    await result(route, state)
  })
  await page.route(stream, route => {
    state.title = '帮我查通知'
    const calls = ['success', 'error'].flatMap((status, index) => {
      const toolCallId = 'notify' + index
      return [
        { type: 'TOOL_CALL_START', toolCallId, toolCallName: 'list_notifications' },
        { type: 'TOOL_CALL_ARGS', toolCallId, delta: '{}' },
        { type: 'TOOL_CALL_END', toolCallId },
        { type: 'TOOL_CALL_RESULT', toolCallId, messageId: 'result' + index, role: 'tool', content: '{}', metadata: { status } }
      ]
    })
    return respond(route, [...calls,
      { type: 'TEXT_MESSAGE_START', messageId: 'reply', role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'reply', delta: '查到一条新通知。' },
      { type: 'TEXT_MESSAGE_END', messageId: 'reply' }
    ])
  })
  await page.goto('/workspace/agent')
  await message(page).fill('帮我查通知')
  await message(page).press('Enter')
  await page.locator('article.user').getByText('帮我查通知').waitFor()
  await page.getByText('正在思考', { exact: true }).waitFor()
  assert.equal(await message(page).textContent(), '')
  assert.ok(await message(page).isEditable())
  await page.keyboard.insertText('顺便查一下待办')
  assert.ok(await button(page, '发送').isDisabled())
  await page.keyboard.press('Enter')
  assert.equal(await message(page).textContent(), '顺便查一下待办')
  release()
  await page.locator('article.assistant').getByText('查到一条新通知。').waitFor()
  await page.getByRole('heading', { name: '帮我查通知' }).waitFor()
  await page.getByText('已查询通知').waitFor()
  await page.getByText('查询通知失败').waitFor()
  assert.equal(await message(page).textContent(), '顺便查一下待办')
  assert.ok(await message(page).evaluate(el => el === document.activeElement))
  assert.equal(await page.locator('article.user').count(), 1)
  assert.equal(await button(page, '继续').count(), 0)
  assert.equal(reads, 0)
})

browserTest('已发送图片在气泡上方，悬停可复制文字和引用名称', async page => {
  const picture = { type: 'image', source: { type: 'data', mimeType: 'image/png', value: image.toString('base64') } } as const
  const text = '看看[代取包裹](cb://task/101?version=3)'
  await setup(page, detail({ timeline: [
    { kind: 'message', role: 'user', itemId: 'pic', content: [picture] },
    { kind: 'message', role: 'user', itemId: 'mixed', content: [{ type: 'text', text }, picture, picture] }
  ] }))
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write'])
  await page.goto(url)
  const rows = page.locator('article.user')
  await rows.last().waitFor()
  assert.equal(await rows.first().locator('.bubble').count(), 0)
  const row = rows.last()
  const photos = row.getByAltText('对话图片')
  const bubble = (await row.locator('.bubble').boundingBox())!
  const photo = (await photos.last().boundingBox())!
  assert.equal(await photos.count(), 2)
  assert.ok(photo.y + photo.height < bubble.y)
  assert.ok(Math.abs(photo.x + photo.width - bubble.x - bubble.width) < 1)
  assert.equal(photo.width, photo.height)
  await row.hover()
  await button(row, '复制文字').click()
  await page.getByText('已复制', { exact: true }).waitFor()
  assert.equal(await page.evaluate(() => navigator.clipboard.readText()), '看看代取包裹')
})

browserTest('新消息靠上显示，短回复保留位置，上翻后长回复不抢滚动', async page => {
  const timeline: TimelineItem[] = Array.from({ length: 18 }, (_, i) => ({
    kind: 'message', role: 'user', itemId: 'message:' + i, content: '之前的问题 ' + i
  }))
  await setup(page, detail({ timeline }))
  let release!: () => void
  let count = 0
  let pending: Promise<void>
  await page.route(stream, async route => {
    const messageId = 'answer' + ++count
    const delta = count === 1 ? '今晚可以去。' : '先确认取件时间。\n\n'.repeat(30)
    await pending
    await respond(route, [
      { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId, delta },
      { type: 'TEXT_MESSAGE_END', messageId }
    ])
  })
  await page.goto(url)
  const scroll = page.locator('.timeline .scroll')
  const position = () => page.waitForFunction(() => {
    const viewport = document.querySelector('.timeline .scroll')!
    const last = viewport.querySelectorAll('article.user')
    const y = last[last.length - 1].getBoundingClientRect().top - viewport.getBoundingClientRect().top
    return y > 16 && y < 32
  })
  for (const text of ['今晚能去吗？', '具体怎么安排？']) {
    if (count) {
      await page.setViewportSize({ width: 390, height: 844 })
      await page.emulateMedia({ reducedMotion: 'reduce' })
    }
    pending = new Promise<void>(resolve => { release = resolve })
    await message(page).fill(text)
    await Promise.all([page.waitForRequest('**/runs/stream'), message(page).press('Enter')])
    await page.getByText('正在思考', { exact: true }).waitFor()
    await position()
    if (text === '今晚能去吗？') {
      release()
      await page.getByText('今晚可以去。').waitFor()
      await position()
      await page.locator('.transcript.moving').waitFor({ state: 'detached' })
      await scroll.evaluate(el => { el.scrollTop -= el.clientHeight })
      await button(page, '回到最新').click()
      await page.waitForFunction(() => {
        const viewport = document.querySelector('.timeline .scroll')!
        const message = viewport.querySelector('article.assistant')!
        const gap = viewport.getBoundingClientRect().bottom - message.getBoundingClientRect().bottom
        return gap > 44 && gap < 100
      })
    } else {
      await scroll.evaluate(el => { el.scrollTop -= 180 })
      await button(page, '回到最新').waitFor()
      const top = await scroll.evaluate(el => el.scrollTop)
      release()
      await page.getByText('先确认取件时间。').last().waitFor()
      assert.equal(await scroll.evaluate(el => el.scrollTop), top)
      await button(page, '回到最新').click()
      await page.waitForFunction(() => {
        const el = document.querySelector('.timeline .scroll')!
        const bottom = el.querySelectorAll('article.assistant')[1].getBoundingClientRect().bottom
        const gap = el.getBoundingClientRect().bottom - bottom
        return gap > 44 && gap < 100
      })
    }
    assert.equal(await page.getByText('正在思考', { exact: true }).count(), 0)
  }
})

browserTest('快速返回的整段回复逐步显示，减少动态效果时直接显示全文', async page => {
  const content = '周末可以在仙林校区接单，建议提前确认送达时间和取件地点。'.repeat(4)
  await setup(page, detail())
  let run = 0
  await page.route(stream, route => {
    const messageId = 'reply-' + ++run
    return respond(route, [
      { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId, delta: content },
      { type: 'TEXT_MESSAGE_END', messageId }
    ])
  })
  await page.goto(url)
  for (const reduced of [false, true]) {
    await page.emulateMedia({ reducedMotion: reduced ? 'reduce' : 'no-preference' })
    await message(page).fill('周末有什么任务？')
    const trace = await page.evaluateHandle(index => {
      const lengths = new Set<number>()
      const observer = new MutationObserver(() => {
        const text = document.querySelectorAll('article.assistant')[index]?.textContent?.trim()
        if (text) lengths.add(text.length)
      })
      observer.observe(document.body, { childList: true, subtree: true, characterData: true })
      return { lengths, observer }
    }, run)
    await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
    await page.locator('article.assistant').nth(run - 1).getByText(content, { exact: true }).waitFor()
    const lengths = await trace.evaluate(({ observer, lengths }) => {
      observer.disconnect()
      return [...lengths]
    })
    await trace.dispose()
    assert.equal(lengths.at(-1), content.length)
    assert.equal(lengths.length > 1, !reduced)
  }
})

browserTest('收到开始事件前断线，保留回显，手动加载后以已保存的消息为准', async page => {
  const state = detail()
  await setup(page, state)
  let reads = 0
  let submissions = 0
  await page.route(thread + '?*', route => {
    reads++
    return result(route, state)
  })
  await page.route(stream, route => {
    submissions++
    state.timeline = [{ kind: 'message', role: 'user', content: '帮我查通知', itemId: 'message:server' }]
    state.executionState = 'running'
    state.isInitiator = true
    return route.abort('connectionreset')
  })
  await page.goto(url)
  await message(page).fill('帮我查通知')
  await button(page, '发送').click()
  await page.getByText('连接已中断').waitFor()
  assert.equal(await message(page).textContent(), '')
  assert.equal(await page.locator('article.user').count(), 1)
  await page.evaluate(() => {
    window.dispatchEvent(new Event('focus'))
    document.dispatchEvent(new Event('visibilitychange'))
  })
  assert.equal(reads, 1)
  await button(page, '重新加载').click()
  await page.getByText('连接已中断').waitFor({ state: 'hidden' })
  await button(page, '停止').waitFor()
  assert.equal(await page.locator('article.user').count(), 1)
  await page.clock.install()
  await page.clock.fastForward(6000)
  state.executionState = 'idle'
  state.timeline.push({ kind: 'message', role: 'assistant', itemId: 'message:reply', content: '已查询。' })
  await button(page, '重新加载').click()
  await page.locator('article.assistant').getByText('已查询。').waitFor()
  assert.equal(reads, 3)
  assert.equal(submissions, 1)
  assert.equal(await page.locator('article.user').count(), 1)
  assert.equal(await message(page).textContent(), '')
})

browserTest('服务端明确拒收后移除回显并恢复图文和原引用', async page => {
  const state = detail()
  await setup(page, state)
  await page.route(stream, route => route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '图片不符合要求' } }))
  await page.goto(url + '?draft=5&version=3')
  await button(page, '移除任务草稿').waitFor()
  await page.locator('.composer .entry.expanded').waitFor()
  assert.equal(await message(page).getAttribute('placeholder'), '输入你的问题…')
  await button(page, '添加内容').click()
  const chooser = page.waitForEvent('filechooser')
  await page.getByRole('menuitem', { name: '添加图片' }).click()
  await (await chooser).setFiles({ name: 'photo.png', mimeType: 'image/png', buffer: image })
  await message(page).press('Control+End')
  await page.keyboard.insertText('  看看这张图  ')
  await button(page, '发送').click()
  await page.getByText('图片不符合要求').waitFor()
  assert.equal(await page.locator('article.user').count(), 0)
  assert.equal(await message(page).textContent(), '任务草稿  看看这张图  ')
  await button(page, '移除图片 1').waitFor()
  await button(page, '移除任务草稿').waitFor()
})

browserTest('从任务详情引用所见版本，追加帖子并移除多余引用，窄屏返回保留输入和顺序', async page => {
  const state = detail()
  await setup(page, state)
  await page.route('**/api/v1/tasks/1', route => result(route, taskDetail({ termsVersion: 3 })))
  await page.route('**/api/v1/content?*', route => {
    const itemType = new URL(route.request().url()).searchParams.get('itemTypes')
    const item = itemType === 'TASK' ? { sourceId: 2, title: '另一份任务' } : { sourceId: 8, title: '求助帖' }
    return result(route, { items: [{ ...item, itemType }], total: 1, size: 8, page: 1 })
  })
  await page.route(api + '/threads', route => result(route, state))
  let sent: AgentSchema<'StreamInput'> | undefined
  await page.route(stream, route => {
    sent = route.request().postDataJSON()
    return respond(route)
  })
  await page.goto('/tasks/1')
  await button(page, '问助手').click()
  await message(page).press('Control+End')
  await page.keyboard.insertText('这两条有关联吗？')
  await button(page, '添加内容').click()
  await page.getByRole('menuitem', { name: /^添加任务 / }).click()
  await page.getByText('另一份任务').click()
  await button(page, '添加到聊天').click()
  await button(page, '添加内容').click()
  await page.getByRole('menuitem', { name: /^添加帖子 / }).click()
  await page.getByText('求助帖').click()
  await button(page, '添加到聊天').click()
  await button(page, '移除另一份任务').click()
  const link = page.getByRole('link', { name: /帮忙取件/ })
  assert.equal(await link.getAttribute('target'), '_blank')
  await page.setViewportSize({ width: 375, height: 812 })
  await link.click()
  await button(page, '问助手').waitFor()
  await page.goBack()
  await message(page).waitFor()
  assert.equal(await message(page).textContent(), '帮忙取件这两条有关联吗？求助帖')
  await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
  assert.equal(sent?.messages[0].content, '[帮忙取件](cb://task/1?version=3)这两条有关联吗？[求助帖](cb://post/8)')
  assert.equal(sent?.messages.length, 1)
})

browserTest('加号面板与输入框等宽，按类型选择后按顺序发给助手', async page => {
  await setup(page, detail())
  async function list(path: string, ...items: object[]) {
    await page.route('**/api/v1/' + path + '?*', route => result(route, { items, total: items.length, page: 1, size: 8 }))
  }
  await list('users/search', { userId: 4, nickname: '小林' })
  await list('notifications', { id: 7, title: '取件提醒' })
  await list('task-drafts/page', { id: 9, title: '代取快递草稿', draftVersion: 5 })
  await list('content', { itemType: 'POST', sourceId: 8, title: '自习室推荐' })
  await list('posts/8/replies', { id: 21, content: '图书馆', childCount: 1 })
  await list('posts/8/replies/21/children', { id: 22, content: '四楼还有座位' })
  await list('users/me/tasks', { id: 3, title: '帮忙搬书', termsVersion: 4, candidateCount: 2 })
  await list('task-applications/mine/page', { task: { title: '拼车' }, application: { taskId: 6, id: 20 } })
  await page.route('**/api/v1/tasks/3/applications', route => result(route, [
    { applicationId: 11, nickname: '小王' }, { applicationId: 12, nickname: '小赵' }
  ]))
  await page.route('**/api/v1/tasks/3', route => result(route, {
    submissions: [{ proof: { id: 13, description: '已送到宿舍' } }],
    negotiations: [{ id: 14, reason: '时间冲突' }]
  }))
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const add = button(page, '添加内容')
  for (const width of [1400, 375]) {
    await page.setViewportSize({ width, height: 810 })
    await message(page).fill(width === 375 ? '第一行\n第二行' : '帮我看看')
    await add.click()
    const menu = page.locator('.composer').getByRole('menu')
    await menu.getByRole('menuitem', { name: '添加图片' }).hover()
    const form = (await page.locator('.composer form').boundingBox())!
    await page.waitForFunction(({ x, width, y }) => {
      const box = document.querySelector('.composer .add-menu')?.getBoundingClientRect()
      return box && Math.abs(box.x - x) < 1 && Math.abs(box.width - width) < 1 && box.bottom <= y && y - box.bottom < 10
    }, form)
    await page.keyboard.press('Escape')
    await menu.waitFor({ state: 'hidden' })
  }
  async function pick(name: string, ...choices: string[]) {
    await add.click()
    await page.getByRole('menuitem', { name: new RegExp('^添加' + name + ' ') }).click()
    const dialog = page.getByRole('dialog', { name: '添加' + name })
    for (const choice of choices) await dialog.getByText(choice, { exact: true }).click()
    await button(dialog, '添加到聊天').click()
    await dialog.waitFor({ state: 'hidden' })
  }
  await pick('任务', '我的任务', '帮忙搬书')
  await pick('同学', '小林')
  await pick('通知', '取件提醒')
  await pick('任务草稿', '代取快递草稿')
  await pick('帖子回复', '自习室推荐', '图书馆', '查看 1 条回复', '四楼还有座位')
  await pick('接单申请', '帮忙搬书', '小王', '小赵')
  await pick('接单申请', '我发出的', '拼车')
  await pick('交付凭证', '帮忙搬书', '已送到宿舍')
  await pick('解除申请', '帮忙搬书', '时间冲突')
  await button(page, '移除小王').click()
  const [request] = await Promise.all([page.waitForRequest(stream), button(page, '发送').click()])
  const body = request.postDataJSON()
  assert.equal(body.forwardedProps?.references, undefined)
  const refs = referenceParts(body.messages[0].content).filter(item => typeof item !== 'string')
  assert.deepEqual(refs.map(item => item.label), [
    '帮忙搬书', '小林', '取件提醒', '代取快递草稿', '图书馆', '四楼还有座位', '小赵', '拼车', '已送到宿舍', '时间冲突'
  ])
  assert.deepEqual(refs.map(item => Object.fromEntries(Object.entries(item).filter(([key]) => key !== 'label'))), [
    { type: 'task', taskId: 3, termsVersion: 4 }, { type: 'user', userId: 4 }, { type: 'notification', notificationId: 7 },
    { type: 'draft', draftId: 9, draftVersion: 5 }, { type: 'reply', postId: 8, replyId: 21 },
    { type: 'reply', postId: 8, replyId: 22 }, { type: 'application', taskId: 3, applicationId: 12 },
    { type: 'application', taskId: 6, applicationId: 20 }, { type: 'proof', taskId: 3, proofId: 13 },
    { type: 'negotiation', taskId: 3, negotiationId: 14 }
  ])
})

browserTest('重新打开聊天时显示保存的名称，缺少名称的记录仅显示类型，链接仍指向原记录', async page => {
  await setup(page, detail({ timeline: [{
    kind: 'message', role: 'user', itemId: 'message:old', content: '看看[代取包裹](cb://task/101?version=3)和[](cb://post/28)'
  }] }))
  await page.goto(url)
  const row = page.locator('article.user')
  assert.equal(await row.getByRole('link', { name: '代取包裹' }).getAttribute('href'), '/tasks/101')
  assert.equal(await row.getByRole('link', { name: '帖子' }).getAttribute('href'), '/posts/28')
  assert.doesNotMatch(await row.innerText(), /#|编号|第.*版|101|28/)
})

browserTest('同名同学可分别勾选，选择跨搜索和视图保留，取消不影响聊天', async page => {
  const state = detail()
  await setup(page, state)
  const people = Array.from({ length: 14 }, (_, i) => ({
    userId: i + 1, nickname: i === 0 || i === 13 ? '小林' : '同学' + i, college: i === 0 ? '商学院' : '数学系'
  }))
  await page.route('**/api/v1/users/search?*', route => {
    const q = new URL(route.request().url()).searchParams
    const size = Number(q.get('size'))
    const current = Number(q.get('page'))
    const matches = people.filter(p => p.nickname.includes(q.get('keyword') ?? ''))
    return result(route, { items: matches.slice((current - 1) * size, current * size), total: matches.length, size, page: current })
  })
  await page.goto(url)
  const dialog = page.getByRole('dialog', { name: '添加同学' })
  async function open() {
    await button(page, '添加内容').click()
    await page.getByRole('menuitem', { name: '添加同学' }).click()
    await dialog.getByText('商学院').waitFor()
    assert.doesNotMatch(await dialog.innerText(), /用户 #|^添加$|添加到聊天|已选择/m)
  }
  await open()
  await dialog.getByText('商学院').click()
  await button(dialog, '取消').click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(await page.locator('.composer .reference').count(), 0)
  await open()
  await dialog.getByText('商学院').click()
  await dialog.locator('.results').evaluate(el => { el.scrollTop = el.scrollHeight })
  const other = dialog.getByRole('button', { name: /小林.*数学系/ })
  await other.click()
  await dialog.getByText('已选择 2 个').waitFor()
  await button(dialog, '网格视图').click()
  await dialog.getByRole('textbox').fill('小林')
  await dialog.getByText('同学1', { exact: true }).waitFor({ state: 'hidden' })
  await other.click()
  await dialog.getByText('已选择 1 个').waitFor()
  await other.click()
  await button(dialog, '列表视图').click()
  assert.equal(await dialog.getByRole('button', { pressed: true }).count(), 2)
  assert.equal(await page.locator('.composer .reference').count(), 0)
  await button(dialog, '添加到聊天').click()
  await dialog.waitFor({ state: 'hidden' })
  const links = page.locator('.composer .reference a')
  assert.deepEqual(await links.allTextContents(), ['小林', '小林'])
  assert.notEqual(await links.first().getAttribute('href'), await links.last().getAttribute('href'))
})

browserTest('编辑草稿时问助手只引用已保存版本，原标签页保留未提交内容', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/task-drafts/5', route => result(route, { ...taskDetail(), id: 5, draftVersion: 6 }))
  await page.goto('/workspace/drafts/5')
  const title = page.getByLabel('任务标题')
  await title.fill('刚改过的标题')
  const [assistant] = await Promise.all([page.context().waitForEvent('page'), button(page, '问助手').click()])
  await assistant.getByRole('link', { name: /任务草稿/ }).waitFor()
  assert.equal(await message(assistant).textContent(), '任务草稿')
  assert.ok(!assistant.url().includes('刚改过的标题'))
  assert.equal(await title.inputValue(), '刚改过的标题')
})

browserTest('两个窗口同步执行权，停止后保留输出并可继续，收尾时停止仍正常结束', async page => {
  const state = detail({ canvases: [canvas('东门', 1)] })
  await setup(page, state)
  const text = '先确认一下取件地点。'
  let owner = ''
  let output: ServerResponse
  let runId = ''
  const frame = (event: object) => 'data: ' + JSON.stringify(event) + '\n\n'
  const server = createServer(async (request, response) => {
    let input = ''
    for await (const chunk of request) input += chunk
    const requestBody = JSON.parse(input)
    runId = requestBody.runId
    output = response
    state.executionState = 'running'
    response.writeHead(200, { 'Content-Type': 'text/event-stream', 'Access-Control-Allow-Origin': '*' })
    state.turnStartedAt = new Date(Date.now() - 4000).toISOString()
    response.write(frame({ type: 'RUN_STARTED', runId, threadId, metadata: { turnStartedAt: state.turnStartedAt } }))
    const resumed = requestBody.forwardedProps.continue
    const messageId = resumed ? 'a2' : 'a1'
    response.write(frame({ type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' }))
    for (const delta of resumed ? ['已确认取件地点。'] : ['先确认一下', '取件地点。']) {
      response.write(frame({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta }))
    }
    if (resumed) response.write(frame({ type: 'TEXT_MESSAGE_END', messageId }))
  })
  server.listen(0, '127.0.0.1')
  try {
    await once(server, 'listening')
    const address = server.address()
    assert.ok(address && typeof address === 'object')
    await page.route(stream, route => {
      owner = header(route)
      return route.continue({ url: 'http://127.0.0.1:' + address.port + '/stream' })
    })
    await page.context().route(thread + '?*', route => result(route, { ...state, isInitiator: state.executionState === 'running' && header(route) === owner }))
    await page.route(thread + '/stop', route => {
      state.executionState = 'idle'
      state.canContinue = true
      state.timeline = [{ kind: 'message', role: 'assistant', itemId: 'message:a1', content: text, turnStartedAt: state.turnStartedAt }]
      state.turnStartedAt = null
      output.end(frame({ type: 'RUN_ERROR', code: 'RUN_CANCELLED', message: '本轮已停止' }))
      return result(route, { cancelled: true })
    })
    await page.goto(url)
    const other = await page.context().newPage()
    await other.goto(url)
    await message(other).fill('请保留这份输入')
    await message(page).fill('代取快递')
    await button(page, '发送').click()
    await page.locator('article.assistant').getByText(text).waitFor()
    await page.getByText('正在回复', { exact: true }).waitFor()
    await page.locator('.history [aria-label="执行中"]').waitFor()
    const elapsed = page.locator('.timer').first()
    const initial = await elapsed.innerText()
    await page.getByText(initial, { exact: true }).waitFor({ state: 'hidden' })
    await other.getByText('其他窗口正在执行').waitFor()
    assert.ok(await message(other).isEditable())
    assert.ok(await button(other, '发送').isDisabled())
    for (const window of [page, other]) assert.ok(await window.locator('.canvas a2ui-surface').evaluate(el => el.hasAttribute('inert')))
    await button(page, '停止').click()
    await page.getByText('已停止', { exact: true }).waitFor()
    await button(page, '继续').waitFor()
    await other.getByText('其他窗口正在执行').waitFor({ state: 'hidden' })
    const stopped = await elapsed.innerText()
    await page.locator('article.assistant').getByText(text).waitFor()
    assert.equal(await button(other, '继续').count(), 0)
    assert.ok(await button(other, '发送').isEnabled())
    assert.equal(await message(other).textContent(), '请保留这份输入')
    assert.equal(await message(other).isEnabled(), true)
    await message(other).fill('')
    await button(other, '继续').waitFor()
    await message(page).fill('另一个问题')
    assert.ok(await button(page, '发送').isEnabled())
    await message(page).fill('')
    await button(page, '继续').waitFor()
    await page.route(stream, route => {
      const input = route.request().postDataJSON()
      assert.equal(input.forwardedProps.continue, true)
      assert.notEqual(input.runId, runId)
      assert.deepEqual(input.messages, [])
      state.canContinue = false
      return route.fallback()
    })
    await page.route(thread + '/stop', route => result(route, { cancelled: false }))
    await button(page, '继续').click()
    await page.locator('article.assistant').getByText('已确认取件地点。').waitFor()
    const resumedAt = await page.locator('.timer').nth(1).innerText()
    await page.waitForFunction(label => document.querySelectorAll('.timer')[1]?.textContent !== label, resumedAt)
    assert.equal(await elapsed.innerText(), stopped)
    await Promise.all([page.waitForResponse('**/stop'), button(page, '停止').click()])
    await button(page, '停止').waitFor()
    assert.equal(await page.getByText('已停止', { exact: true }).count(), 0)
    state.executionState = 'idle'
    state.timeline.push({ kind: 'message', role: 'assistant', itemId: 'message:a2', content: '已确认取件地点。' })
    await page.route(thread + '/steer', route => route.abort('connectionreset'))
    await message(page).fill('改到下午')
    await button(page, '发送').click()
    await page.getByText(/未能确认补充要求/).waitFor()
    assert.equal(await message(page).textContent(), '')
    assert.equal(await page.locator('article.user').getByText('改到下午').count(), 1)
    output!.write(frame({ type: 'RUN_FINISHED', threadId, runId, metadata: { finalAnswerId: 'a2', durationMs: 6100 } }))
    await button(page, '发送').waitFor()
    assert.ok(await button(page, '发送').isDisabled())
    assert.equal(await page.getByText('已停止', { exact: true }).count(), 0)
    await page.route(stream, route => respond(route))
    await message(page).fill('下一轮')
    await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
    output!.end()
    await page.locator('article.user').getByText('下一轮').waitFor()
    assert.equal(await page.getByText('连接已中断').count(), 0)
    await page.reload()
    await page.locator('article.assistant').getByText('已确认取件地点。').waitFor()
    await page.locator('article.assistant').getByText(text).waitFor()
    assert.equal(await button(page, '继续').count(), 0)
  } finally {
    server.closeAllConnections()
    server.close()
  }
})

browserTest('执行中登录过期时先续期再核对历史，已受理的输入不重发', async page => {
  const state = detail()
  await setup(page, state)
  let runs = 0
  const tokens: string[] = []
  await page.route('**/api/v1/auth/refresh', route => result(route, { accessToken: runs ? token + '2' : token }))
  await page.route(thread + '?*', route => {
    tokens.push(route.request().headers().authorization)
    return result(route, state)
  })
  await page.route(stream, route => {
    runs++
    state.timeline = [{ kind: 'message', role: 'user', itemId: 'message:saved', content: '帮我看看' }]
    state.canContinue = true
    return respond(route, [{ type: 'RUN_ERROR', message: '登录需要续期', code: 'AUTHENTICATION_REQUIRED' }], false)
  })
  await page.goto(url)
  await message(page).fill('帮我看看')
  await Promise.all([page.waitForResponse('**/threads/conversation?*'), button(page, '发送').click()])
  await page.getByText('登录需要续期').waitFor()
  await button(page, '继续').waitFor()
  assert.equal(tokens.at(-1), 'Bearer ' + token + '2')
  assert.equal(await page.locator('article.user').count(), 1)
  assert.equal(runs, 1)
})

browserTest('切换窄屏抽屉保留对话输入与编辑内容，关闭后可以重新打开编辑区', async page => {
  const state = detail({ title: '帮我准备一份图书馆代取快递的任务草稿', canvases: [canvas('东门', 1)] })
  await setup(page, state)
  await page.route(thread + '/canvases/draft', route => {
    const change = route.request().postDataJSON()
    state.canvases = [canvas(change.data?.fields.location ?? '北门', change.revision + (change.data ? 1 : 0), change.open ?? true)]
    return result(route, state.canvases[0])
  })
  await page.goto(url)
  await message(page).fill('等一下发出')
  const location = page.locator('.canvas input[type=text]')
  await location.fill('北门')
  await page.setViewportSize({ width: 320, height: 740 })
  await page.locator('.el-drawer .canvas').waitFor()
  assert.equal(await location.inputValue(), '北门')
  await button(page, '收起编辑区').click()
  const edit = button(page, '编辑区')
  await edit.waitFor()
  assert.ok((await edit.locator('svg').boundingBox())!.width >= 16)
  assert.equal(await message(page).textContent(), '等一下发出')
  await edit.click()
  await button(page, '返回画布列表').click()
  await page.locator('.canvas').getByText('会话画布', { exact: true }).waitFor()
  assert.equal(await page.locator('.canvas [aria-current=true]').count(), 0)
  await page.getByText('填写地点和报酬。').click()
  await button(page, '返回画布列表').waitFor()
  await page.setViewportSize({ width: 1280, height: 800 })
  await page.locator('.side-editor').waitFor()
  assert.equal(await location.inputValue(), '北门')
  assert.equal(await message(page).textContent(), '等一下发出')
  assert.equal(state.canvases[0].open, true)
})

browserTest('等待审批继续计时，最终回答折叠中间过程，重开后仍可展开且保留办理结果', async page => {
  const turnStartedAt = new Date(Date.now() - 8000).toISOString()
  const approval = { actionName: 'publish_task', actionTitle: '发布任务', toolCallId: 'publish', summary: { title: '代取快递' }, riskSummary: '将冻结 10 积分' }
  const state = detail({
    executionState: 'waiting', turnStartedAt,
    pendingInterrupts: [{ interruptId: 'approve', reason: 'tool_approval', message: '', approval }],
    timeline: [
      { kind: 'message', role: 'user', itemId: 'message:user', content: '查查通知，再发布代取任务。', turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:plan', content: '我先查一下通知。', turnStartedAt },
      { kind: 'tool_call', itemId: 'call:read', toolCallId: 'read', name: 'get_unread_count', arguments: {}, turnStartedAt },
      { kind: 'tool_result', itemId: 'result:read', toolCallId: 'read', status: 'success', content: '{"unreadCount":3}', turnStartedAt },
      { kind: 'message', role: 'user', itemId: 'message:steer', content: '时间改到下午。', turnStartedAt },
      { kind: 'tool_call', itemId: 'call:publish', toolCallId: 'publish', name: 'publish_task', arguments: {}, turnStartedAt }
    ]
  })
  await setup(page, state)
  const progress = '我再核对一下发布时间。'
  const content = '任务已发布，你还有 3 条未读通知。'
  await page.route(stream, route => {
    const run = { threadId, runId: route.request().postDataJSON().runId }
    state.executionState = 'idle'
    state.pendingInterrupts = []
    state.turnStartedAt = null
    state.timeline.push(
      { kind: 'decision', itemId: 'decision:p', decision: 'approve', toolCallId: 'publish', approval, turnStartedAt },
      { kind: 'tool_result', itemId: 'result:p', toolCallId: 'publish', status: 'success', content: '{"id":44}', turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:answer', content: progress, turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:answer:1', content, durationMs: 12600, turnStartedAt }
    )
    const events = [
      { type: 'RUN_STARTED', ...run, metadata: { turnStartedAt } },
      { type: 'TOOL_CALL_RESULT', role: 'tool', toolCallId: 'publish', messageId: 'p', content: '{"id":44}', metadata: { status: 'success' } },
      { type: 'TEXT_MESSAGE_START', messageId: 'answer', role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'answer', delta: progress },
      { type: 'TEXT_MESSAGE_END', messageId: 'answer' },
      { type: 'TEXT_MESSAGE_START', messageId: 'answer:1', role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'answer:1', delta: content },
      { type: 'TEXT_MESSAGE_END', messageId: 'answer:1' },
      { type: 'RUN_FINISHED', ...run, metadata: { finalAnswerId: 'answer:1', durationMs: 12600 } }
    ]
    return route.fulfill({ contentType: 'text/event-stream', body: events.map(e => 'data: ' + JSON.stringify(e) + '\n\n').join('') })
  })
  await page.goto(url)
  await page.getByText('未读通知 3 条').waitFor()
  const timer = page.getByText(/^已工作 \d+ 秒$/)
  const before = await timer.innerText()
  await page.getByText(before, { exact: true }).waitFor({ state: 'hidden' })
  assert.notEqual(await timer.innerText(), before)
  await button(page, '同意').click()
  for (const reload of [false, true]) {
    if (reload) await page.reload()
    const toggle = button(page, '已工作 12 秒')
    await toggle.waitFor()
    await page.getByText(content).waitFor()
    await page.getByText('时间改到下午。').waitFor()
    await page.getByText('已同意', { exact: true }).waitFor()
    await page.getByRole('link', { name: '查看任务' }).waitFor()
    assert.equal(await toggle.getAttribute('aria-expanded'), 'false')
    assert.equal(await page.getByText('未读通知 3 条').count(), 0)
    assert.equal(await page.getByText('我先查一下通知。').count(), 0)
    assert.equal(await page.getByText(progress).count(), 0)
    await toggle.click()
    await page.getByText('未读通知 3 条').waitFor()
    await page.getByText('我先查一下通知。').waitFor()
    await page.getByText(progress, { exact: true }).waitFor()
    assert.equal(await page.getByText(content).count(), 1)
    await toggle.click()
    assert.equal(await page.getByText('未读通知 3 条').count(), 0)
  }
})

browserTest('输入框按可用宽度展开，长文在框内滚动，删短后恢复单行', async page => {
  await setup(page, detail())
  await page.goto(url)
  const input = message(page)
  const entry = page.locator('.composer .entry')
  await input.fill('下午能送到吗？')
  const height = (await entry.boundingBox())!.height
  await input.press('Shift+Enter')
  await page.locator('.entry.expanded').waitFor()
  assert.ok((await entry.boundingBox())!.height > height)
  await input.fill('帮我查一下仙林校区的任务，尽量选下午三点之前能送到的。')
  await page.locator('.entry:not(.expanded)').waitFor()
  await page.setViewportSize({ width: 375, height: 812 })
  await page.locator('.entry.expanded').waitFor()
  await input.fill('校园互助'.repeat(150))
  await page.waitForFunction(() => {
    const el = document.querySelector('.composer .tiptap')!
    return el.scrollHeight > el.clientHeight && el.clientHeight > 100
  })
  const layout = await input.evaluate(el => {
    el.scrollTop = el.scrollHeight
    return { height: el.clientHeight, top: el.scrollTop, line: parseFloat(getComputedStyle(el).lineHeight) }
  })
  assert.ok(layout.top > 0 && layout.height <= layout.line * 6 + 1)
  assert.ok((await button(page, '发送').boundingBox())!.y > (await input.boundingBox())!.y + layout.height)
  await input.fill('好的')
  await page.locator('.entry:not(.expanded)').waitFor()
  assert.equal((await entry.boundingBox())!.height, height)
})

browserTest('粘贴图片和文字换行共用展开布局，清空附件后恢复单行', async page => {
  await setup(page, detail())
  await page.goto(url)
  const input = message(page)
  const composer = page.locator('.composer')
  const field = async () => input.evaluate(el => {
    const rect = el.getBoundingClientRect()
    const button = el.closest('form')!.querySelector('.send')!.getBoundingClientRect()
    return { width: rect.width, height: rect.height, gap: button.top - rect.bottom }
  })
  await input.focus()
  const compact = await field()
  await input.press('Shift+Enter')
  await composer.locator('.expanded').waitFor()
  const expanded = await field()
  assert.ok(expanded.height >= compact.height * 2 - 1)
  await input.fill('')
  await composer.locator('.entry:not(.expanded)').waitFor()
  await input.evaluate((el, bytes) => {
    const data = new DataTransfer()
    data.items.add(new File([new Uint8Array(bytes)], '截图.png', { type: 'image/png' }))
    el.dispatchEvent(new ClipboardEvent('paste', { clipboardData: data, bubbles: true, cancelable: true }))
  }, [...image])
  await composer.getByAltText('待发送图片').waitFor()
  assert.deepEqual(await field(), expanded)
  assert.equal(await input.getAttribute('placeholder'), '输入你的问题…')
  assert.equal(await input.evaluate(el => document.activeElement === el), true)
  assert.equal(await button(page, '发送').isEnabled(), true)
  await page.keyboard.type('hi')
  await button(page, '移除图片 1').click()
  await composer.locator('.entry:not(.expanded)').waitFor()
  assert.equal(await input.textContent(), 'hi')
  assert.equal(await input.evaluate(el => document.activeElement === el), true)
  assert.deepEqual(await field(), compact)
})

browserTest('等待接收时可以续写，拒收后保留原消息和新草稿', async page => {
  await setup(page, detail())
  let reject!: () => void
  const gate = new Promise<void>(resolve => { reject = resolve })
  let sends = 0
  await page.route(stream, async route => {
    sends++
    await gate
    await route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '消息未被接收' } })
  })
  await page.goto(url)
  await message(page).fill('原来的要求')
  await Promise.all([page.waitForRequest('**/runs/stream'), button(page, '发送').click()])
  await page.keyboard.insertText('后来补充的要求')
  assert.ok(await button(page, '发送').isDisabled())
  await page.keyboard.press('Enter')
  assert.equal(await message(page).textContent(), '后来补充的要求')
  reject()
  await page.getByText('消息未被接收').waitFor()
  assert.equal(await message(page).innerText(), '原来的要求\n后来补充的要求')
  assert.equal(sends, 1)
})

browserTest('句中 @ 搜索支持键盘插入、退格和撤销，重复引用按正文顺序发送', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: 2, nickname: '小林' }, { userId: 3, nickname: '林[一]' }], total: 2, page: 1, size: 2
  }))
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const input = message(page)
  await input.fill('请问能帮忙吗')
  for (let i = 0; i < 4; i++) await page.keyboard.press('ArrowLeft')
  await page.keyboard.insertText('@林')
  const menu = page.getByRole('menu', { name: '添加内容' })
  await menu.getByText('小林').waitFor()
  await input.press('ArrowDown')
  await input.press('Enter')
  await menu.waitFor({ state: 'hidden' })
  assert.equal(await input.textContent(), '请问林[一]能帮忙吗')
  await input.press('Backspace')
  assert.equal(await input.textContent(), '请问能帮忙吗')
  await input.press('Control+z')
  assert.equal(await input.textContent(), '请问林[一]能帮忙吗')
  await input.press('Control+End')
  await page.keyboard.insertText('？@林')
  await menu.getByText('林[一]').click()
  const [sent] = await Promise.all([page.waitForRequest(stream), input.press('Enter')])
  const link = '[林\\[一\\]](cb://user/3)'
  assert.equal(sent.postDataJSON().messages[0].content, '请问' + link + '能帮忙吗？' + link)
  await page.locator('article.user a').last().waitFor()
  assert.equal(await page.locator('article.user a').count(), 2)
  await input.press('Control+z')
  assert.equal(await input.textContent(), '')
})

browserTest('运行中可以单独发送行内引用，退出搜索后保留输入', async page => {
  await setup(page, detail({ executionState: 'running', isInitiator: true }))
  await page.route('**/api/v1/task-drafts/page?*', route => result(route, {
    items: [{ id: 9, title: '取件', draftVersion: 5 }], total: 1, page: 1, size: 2
  }))
  await page.route(thread + '/steer', route => result(route, { accepted: true }))
  await page.goto(url)
  const input = message(page)
  await input.fill('@取件')
  const menu = page.getByRole('menu', { name: '添加内容' })
  await menu.getByText('取件').waitFor()
  await input.press('Escape')
  await menu.waitFor({ state: 'hidden' })
  assert.equal(await input.textContent(), '@取件')
  await input.fill('')
  await page.keyboard.insertText('@取件')
  await menu.getByText('取件').click()
  const [sent] = await Promise.all([page.waitForRequest(thread + '/steer'), button(page, '发送').click()])
  assert.equal(sent.postDataJSON().messages[0].content, '[取件](cb://draft/9?version=5)')
  await button(page, '停止').waitFor()
})

browserTest('加号多选插入原光标位置，一次撤销整批选择，粘贴保留换行和引用', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: 2, nickname: '小林' }, { userId: 3, nickname: '小赵' }], total: 2, page: 1, size: 2
  }))
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const input = message(page)
  await input.fill('请来')
  await page.keyboard.press('ArrowLeft')
  await button(page, '添加内容').click()
  await page.getByRole('menuitem', { name: /^添加同学 / }).click()
  const dialog = page.getByRole('dialog', { name: '添加同学' })
  await dialog.getByText('小赵').click()
  await dialog.getByText('小林').click()
  await button(dialog, '添加到聊天').click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(await input.textContent(), '请小赵小林来')
  await input.press('Control+z')
  assert.equal(await input.textContent(), '请来')
  await input.evaluate(el => {
    const data = new DataTransfer()
    data.setData('text/plain', '看[代取快递](cb://task/9?version=2)\n明天再')
    el.dispatchEvent(new ClipboardEvent('paste', { clipboardData: data, bubbles: true, cancelable: true }))
  })
  await input.getByRole('link', { name: '代取快递' }).waitFor()
  const beforeConfirm = await input.innerText()
  await input.dispatchEvent('keydown', { key: 'Enter', isComposing: true })
  assert.equal(await input.innerText(), beforeConfirm)
  const [sent] = await Promise.all([page.waitForRequest(stream), input.press('Enter')])
  assert.equal(sent.postDataJSON().messages[0].content, '请看[代取快递](cb://task/9?version=2)\n明天再来')
})

browserTest('@ 与加号共用添加面板，从分类多选后只替换光标处的 @', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: 2, nickname: '小林' }, { userId: 3, nickname: '小赵' }], total: 2, page: 1, size: 2
  }))
  await page.goto(url)
  const input = message(page)
  await input.fill('请来')
  const panel = page.locator('.composer .add-menu')
  await button(page, '添加内容').click()
  const plus = await panel.boundingBox()
  await page.keyboard.press('Escape')
  await input.press('Control+End')
  await page.keyboard.press('ArrowLeft')
  await page.keyboard.insertText('@')
  await panel.getByRole('menuitem', { name: /添加同学/ }).waitFor()
  assert.equal((await panel.boundingBox())!.width, plus!.width)
  assert.equal(await input.evaluate(el => el === document.activeElement), true)
  await input.press('ArrowDown')
  await input.press('ArrowDown')
  await input.press('Enter')
  const dialog = page.getByRole('dialog', { name: '添加同学' })
  await dialog.getByText('小林').click()
  await dialog.getByText('小赵').click()
  await button(dialog, '添加到聊天').click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(await input.textContent(), '请小林小赵来')
  await panel.waitFor({ state: 'hidden' })
  await input.press('Control+z')
  assert.equal(await input.textContent(), '请@来')
})

browserTest('@ 关键词同时匹配分类和记录，方向键跨过分组标题，分类内多选替换搜索词', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/content?*', route => {
    const itemType = new URL(route.request().url()).searchParams.get('itemTypes')
    const item = itemType === 'TASK' ? { sourceId: 2, title: '取件任务' } : { sourceId: 8, title: '任务发布指南' }
    return result(route, { items: [{ ...item, itemType }], total: 1, size: 2, page: 1 })
  })
  await page.route('**/api/v1/task-drafts/page?*', route => result(route, {
    items: [{ id: 9, title: '搬书任务', draftVersion: 2 }], total: 1, page: 1, size: 2
  }))
  await page.goto(url)
  const input = message(page)
  const menu = page.getByRole('menu', { name: '添加内容' })
  await input.fill('看看@任务')
  await menu.getByText('搬书任务').waitFor()
  assert.deepEqual(await menu.getByRole('group').evaluateAll(groups => groups.map(group => group.ariaLabel)),
    ['分类', '任务', '帖子', '任务草稿'])
  const entries = menu.getByRole('group', { name: '分类' }).getByRole('menuitem')
  assert.equal(await entries.count(), 2)
  assert.equal(await menu.getByRole('group', { name: '任务', exact: true }).getByRole('menuitem').innerText(), '取件任务')
  for (let i = 0; i < 3; i++) await input.press('ArrowDown')
  await input.press('Enter')
  assert.equal(await input.textContent(), '看看任务发布指南')
  await page.keyboard.insertText('和@任务')
  await menu.getByText('搬书任务').waitFor()
  await entries.first().click()
  const dialog = page.getByRole('dialog', { name: '添加任务' })
  await dialog.getByText('取件任务').click()
  await button(dialog, '添加到聊天').click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(await input.textContent(), '看看任务发布指南和取件任务')
  assert.deepEqual(await input.getByRole('link').allTextContents(), ['任务发布指南', '取件任务'])
})

browserTest('拒收恢复草稿后，选择同学不会覆盖恢复的原文', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: 4, nickname: '小林' }], total: 1, page: 1, size: 2
  }))
  let reject!: () => void
  const gate = new Promise<void>(resolve => { reject = resolve })
  await page.route(stream, async route => {
    await gate
    await route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '消息未被接收' } })
  }, { times: 1 })
  await page.goto(url)
  const input = message(page)
  await input.fill('原来的要求')
  await Promise.all([page.waitForRequest(stream), button(page, '发送').click()])
  await page.keyboard.insertText('后来@')
  await page.getByRole('menuitem', { name: /添加同学/ }).click()
  const dialog = page.getByRole('dialog', { name: '添加同学' })
  await dialog.getByText('小林').click()
  reject()
  await page.getByText('消息未被接收').waitFor()
  await button(dialog, '添加到聊天').click()
  await dialog.waitFor({ state: 'hidden' })
  await page.route(stream, route => respond(route))
  const [sent] = await Promise.all([page.waitForRequest(stream), input.press('Enter')])
  assert.equal(sent.postDataJSON().messages[0].content, '原来的要求\n后来@[小林](cb://user/4)')
})

browserTest('@ 搜索区分请求失败和没有结果，部分失败时仍能选择其余结果', async page => {
  await setup(page, detail())
  await page.goto(url)
  const input = message(page)
  const menu = page.getByRole('menu', { name: '添加内容' })
  await input.fill('@小林')
  await menu.getByText('没有匹配的内容').waitFor()
  await page.route(/\/api\/v1\/(content|users\/search|notifications|task-drafts\/page)\?/, route =>
    route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '搜索服务不可用' } }))
  await input.fill('@小赵')
  await menu.getByText('搜索失败，请稍后再试').waitFor()
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: 4, nickname: '小林' }], total: 1, page: 1, size: 2
  }))
  await input.fill('@小')
  await menu.getByText('部分内容搜索失败').waitFor()
  await menu.getByText('小林').click()
  assert.equal(await input.textContent(), '小林')
})
