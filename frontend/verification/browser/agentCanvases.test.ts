import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { Route } from 'playwright'
import type { AgentSchema, Canvas } from '@/api/agent'
import { canvas, canvasState, detail, message, respond, setup, stream, thread, threadId, url } from './agentFixture'
import { browserTest, button, result } from './fixture'

function canvasResult(route: Route, item: Canvas) {
  const { operations, ...info } = item
  return result(route, route.request().postDataJSON().open ? { ...info, operations } : info)
}

browserTest('正文引用可以打开会话画布，收起后再次展开沿用当前编辑器', async page => {
  const draft = canvas('北门', 1, false)
  const content = '[打开拟稿](cb://surface/' + draft.surfaceId + ')\n\n[失效引用](cb://surface/' + uuid(204) + ')'
  await setup(page, detail({
    ...canvasState(draft),
    timeline: [{ kind: 'message', role: 'assistant', itemId: 'message:draft', content }]
  }))
  let opens = 0
  await page.route(thread + '/canvases/' + uuid(201), route => {
    opens++
    return canvasResult(route, { ...draft, open: true })
  })
  await page.goto(url)
  await page.getByText('失效引用', { exact: true }).waitFor()
  assert.equal(await button(page, '失效引用').count(), 0)
  const open = button(page, '打开拟稿')
  await open.click()
  const input = page.locator('.canvas input[type=text]')
  assert.equal(await input.inputValue(), '北门')
  await button(page, '收起编辑区').click()
  await open.click()
  await input.waitFor()
  assert.equal(opens, 1)
})

browserTest('单独更新画布时可以展开用时，刷新后仍显示一次操作和最新画布', async page => {
  const state = detail(canvasState(canvas('东门', 1)))
  await setup(page, state)
  await page.route(stream, route => {
    const run = { threadId, runId: route.request().postDataJSON().runId }
    const turnStartedAt = new Date().toISOString()
    const toolCallId = 'patch'
    const content = '地点已修改。'
    const editor = canvas('北门', 2)
    Object.assign(state, canvasState(editor))
    state.timeline = [
      { kind: 'message', role: 'user', itemId: 'message:user', content: '换到北门', turnStartedAt },
      { kind: 'tool_call', name: 'update_canvas', itemId: 'call:patch', arguments: {}, toolCallId, turnStartedAt },
      { kind: 'tool_result', status: 'success', content: '{}', itemId: 'result:patch', toolCallId, turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:answer', content, turnStartedAt, durationMs: 7100 }
    ]
    const events = [
      { type: 'RUN_STARTED', ...run, metadata: { turnStartedAt } },
      { type: 'TOOL_CALL_START', toolCallId, toolCallName: 'update_canvas' },
      { type: 'TOOL_CALL_ARGS', toolCallId, delta: '{"surface_id":"' + editor.surfaceId + '","revision":1,"data_path":"/fields/location","value":"北门"}' },
      { type: 'TOOL_CALL_END', toolCallId },
      { type: 'ACTIVITY_SNAPSHOT', messageId: uuid(201), activityType: 'a2ui-surface', content: {
        surfaceId: uuid(201), presentation: 'canvas', title: editor.title, summary: editor.summary, revision: 2, open: true, baseRevision: 1, a2ui_operations: editor.operations.slice(-1)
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
  const second = { ...canvas('西门', 2, true, uuid(202)), title: '送件安排', summary: '填写送达地点。' }
  const closed = { ...canvas('南门', 3, false, uuid(203)), title: '苏州校区图书馆代取资料并送至学生宿舍楼的旧草稿', summary: '已归档的取件地点。' }
  await setup(page, detail(canvasState(draft, { ...second, open: false }, closed)))
  const snapshot = ({ operations, ...info }: Canvas, baseRevision?: number) => ({
    type: 'ACTIVITY_SNAPSHOT', messageId: info.surfaceId, activityType: 'a2ui-surface',
    content: { ...info, presentation: 'canvas', baseRevision, a2ui_operations: baseRevision ? [] : operations }
  })
  const events = [
    snapshot(second), snapshot(draft), snapshot({ ...draft, revision: 2, title: '搬书任务', summary: '搬运图书。' }, 1),
    snapshot({ ...second, open: false, revision: 3, title: '送件计划' }, 2), snapshot({ ...closed, open: true })
  ]
  const reads: string[] = []
  await page.route(thread + '/canvases/*', route => {
    reads.push(route.request().url())
    return route.abort()
  })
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
    ['改成搬书任务', '搬书任务', '东门'], ['把另一份改名为送件计划', '搬书任务', '东门'],
    ['重开旧草稿', closed.title, '南门']
  ]) {
    await message(page).fill(request)
    await Promise.all([page.waitForResponse(stream), button(page, '发送').click()])
    await panel.getByText(title, { exact: true }).waitFor()
    assert.equal(await input.inputValue(), value)
  }
  assert.deepEqual(contexts, [{ [uuid(201)]: 1 }, { [uuid(202)]: 2 }, { [uuid(201)]: 1 }, { [uuid(201)]: 2 }, { [uuid(201)]: 2 }])
  assert.deepEqual(reads, [])
  await page.setViewportSize({ width: 320, height: 740 })
  await page.locator('.el-drawer .canvas').waitFor()
  assert.ok(await panel.locator('header').evaluate(el => el.scrollWidth <= el.clientWidth))
  await button(panel, '收起编辑区').click()
  await button(page, '画布列表').click()
  const list = page.locator('.floating')
  await list.getByText('搬运图书。').waitFor()
  await list.getByText('送件计划').waitFor()
  const current = list.locator('[aria-current=true]')
  assert.ok((await current.textContent())?.includes(closed.title))
  await current.click()
  await input.waitFor()
  assert.equal(await input.inputValue(), '南门')
})

browserTest('从浮动列表切换前保存编辑，另一窗口同步画布切换和返回列表', async page => {
  const draft = canvas('东门', 1)
  const second = { ...canvas('西门', 2, false, uuid(202)), title: '送件安排', summary: '填写送达地点。' }
  const state = detail(canvasState(draft, second))
  const changes: AgentSchema<'CanvasChange'>[] = []
  await setup(page, state)
  await page.context().route(thread + '/canvases/*', route => {
    const change = route.request().postDataJSON()
    changes.push(change)
    const target = [draft, second].find(item => route.request().url().endsWith('/' + item.surfaceId))!
    if (change.data) Object.assign(target, canvas(change.data.fields.location, change.revision + 1))
    if (change.open !== undefined) for (const item of [draft, second]) item.open = change.open && item === target
    Object.assign(state, canvasState(draft, second))
    return canvasResult(route, target)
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
  const second = { ...canvas('西门', 2, false, uuid(202)), title: '送件安排' }
  await setup(page, detail(canvasState(draft, second)))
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

browserTest('旧画布存在冲突时保留本地编辑，用户核对后再同步另一窗口的当前画布', async page => {
  const draft = canvas('东门', 1)
  const second = { ...canvas('西门', 1, false, uuid(202)), title: '送件安排' }
  const state = detail(canvasState(draft, second))
  await setup(page, state)
  const other = await page.context().newPage()
  await page.context().route(thread + '/canvases/*', route => {
    if (route.request().method() === 'GET') return result(route, draft)
    const body = route.request().postDataJSON()
    if (body.open) {
      draft.open = false
      second.open = true
    } else {
      if (body.revision !== draft.revision) return route.fulfill({ status: 409, json: { code: 'BUSINESS_CONFLICT', message: '编辑内容已更新' } })
      Object.assign(draft, canvas(body.data.fields.location, draft.revision + 1, draft.open))
    }
    Object.assign(state, canvasState(draft, second))
    return canvasResult(route, body.open ? second : draft)
  })
  const field = '.canvas input[type=text]'
  await Promise.all([page.goto(url), other.goto(url)])
  await Promise.all([page.locator(field).waitFor(), other.locator(field).waitFor()])
  await other.locator(field).fill('北门')
  await page.locator(field).fill('南门')
  await button(other, '画布列表').click()
  await other.locator('.floating').getByText(second.title).click()
  await other.locator('.canvas header').getByText(second.title).waitFor()
  await button(page, '保留我的编辑').waitFor()
  assert.equal(await page.locator(field).last().inputValue(), '南门')
  await page.locator('.canvas header').getByText(draft.title).waitFor()
  await button(page, '保留我的编辑').click()
  await page.locator('.canvas header').getByText(second.title).waitFor()
  assert.equal(await page.locator(field).inputValue(), '西门')
  assert.equal(draft.revision, 3)
  assert.equal(draft.open, false)
  const sent = page.waitForRequest(stream)
  await page.route(stream, route => respond(route))
  await message(page).fill('请看一下送件安排')
  await button(page, '发送').click()
  assert.deepEqual((await sent).postDataJSON().forwardedProps.canvasRevisions, { [uuid(202)]: 1 })
})

browserTest('同步其他窗口的关闭操作前保存，失败后保留编辑，重试成功再回列表', async page => {
  const state = detail(canvasState(canvas('东门', 1)))
  await setup(page, state)
  const other = await page.context().newPage()
  await other.route(thread + '/canvases/' + uuid(201), route => {
    const closed = canvas('东门', 1, false)
    Object.assign(state, canvasState(closed))
    return canvasResult(route, closed)
  })
  let failed = true
  await page.route(thread + '/canvases/' + uuid(201), route => {
    if (failed) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '写入失败' } })
    const saved = canvas(route.request().postDataJSON().data.fields.location, 2, false)
    Object.assign(state, canvasState(saved))
    return canvasResult(route, saved)
  })
  await Promise.all([page.goto(url), other.goto(url)])
  const input = page.locator('.canvas input[type=text]')
  await button(other, '返回画布列表').waitFor()
  await input.fill('北门')
  await button(other, '返回画布列表').click()
  await other.locator('.canvas header').getByText('会话画布').waitFor()
  await page.getByText('保存失败，请重试').waitFor()
  assert.equal(await input.inputValue(), '北门')
  failed = false
  await button(page.locator('.canvas'), '重试').click()
  await page.locator('.canvas header').getByText('会话画布').waitFor()
  assert.equal(state.canvases[0].revision, 2)
})

browserTest('切换会话和离开助手前保存画布，仅未保存或保存中触发原生离页提醒', async page => {
  const state = detail(canvasState(canvas('东门', 1)))
  await setup(page, state)
  let allow = false
  let finish!: () => void
  const paused = new Promise<void>(resolve => { finish = resolve })
  await page.route(thread + '/canvases/' + uuid(201), async route => {
    if (!allow) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '写入失败' } })
    await paused
    const change = route.request().postDataJSON()
    const saved = canvas(change.data.fields.location, change.revision + 1)
    Object.assign(state, canvasState(saved))
    return canvasResult(route, saved)
  })
  const warns = () => page.evaluate(() => !window.dispatchEvent(new Event('beforeunload', { cancelable: true })))
  const input = page.locator('.canvas input[type=text]')
  const create = page.getByRole('link', { name: '新建对话' })
  const home = page.getByRole('link', { name: '发现', exact: true }).first()
  await page.goto(url)
  await input.waitFor()
  assert.equal(await warns(), false)
  await input.fill('北门')
  assert.ok(await warns())
  await create.click()
  await page.getByText('保存失败，请重试').waitFor()
  assert.equal(await page.getByText('写入失败').count(), 0)
  assert.equal(new URL(page.url()).pathname, url)
  assert.equal(await input.inputValue(), '北门')
  allow = true
  const request = page.waitForRequest(thread + '/canvases/' + uuid(201))
  await create.click()
  await request
  assert.ok(await warns())
  assert.equal(new URL(page.url()).pathname, url)
  await input.fill('西门')
  finish()
  await page.waitForURL('**/agent')
  assert.equal(await warns(), false)
  await page.getByRole('navigation', { name: '历史会话' }).getByText(state.title!).click()
  assert.equal(await input.inputValue(), '西门')
  allow = false
  await input.fill('南门')
  await home.click()
  await page.getByText('保存失败，请重试').waitFor()
  assert.equal(await page.getByText('写入失败').count(), 0)
  assert.equal(new URL(page.url()).pathname, url)
  assert.equal(await input.inputValue(), '南门')
  allow = true
  await home.click()
  await page.waitForURL(new URL('/?tab=latest', page.url()).href)
  assert.equal(await warns(), false)
  assert.equal(state.activeCanvas?.revision, 4)
})

browserTest('拖动编辑区左边缘调整并记住宽度，双击恢复默认宽度', async page => {
  await setup(page, detail(canvasState(canvas('东门', 1))))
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
  const state = detail(canvasState(canvas('东门', 1)))
  await setup(page, state)
  const saves: AgentSchema<'CanvasChange'>[] = []
  const runs: AgentSchema<'StreamInput'>[] = []
  await page.route(thread + '/canvases/' + uuid(201), route => {
    if (route.request().method() === 'GET') return result(route, state.activeCanvas)
    const change = route.request().postDataJSON()
    saves.push(change)
    if (saves.length === 1) {
      Object.assign(state, canvasState(canvas('南门', 2)))
      return route.fulfill({ status: 409, json: { code: 'BUSINESS_CONFLICT', message: '编辑内容已更新' } })
    }
    const saved = canvas(change.data?.fields.location ?? '北门', change.revision + (change.data ? 1 : 0), change.open)
    Object.assign(state, canvasState(saved))
    return canvasResult(route, saved)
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
  await button(page, '保留我的编辑').waitFor()
  assert.equal(await page.getByText('编辑内容已更新', { exact: true }).count(), 0)
  assert.equal(runs.length, 0)
  assert.equal(await message(page).textContent(), '报酬再加五块')
  await page.getByText('查看最新版本').click()
  assert.equal(await page.locator('.canvas details input[type=text]').inputValue(), '南门')
  assert.equal(await location.inputValue(), '北门')
  await button(page, '保留我的编辑').click()
  await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
  assert.equal(saves[1].revision, 2)
  assert.deepEqual(runs[0].forwardedProps?.canvasRevisions, { [uuid(201)]: 3 })
  assert.deepEqual(runs[0].forwardedProps?.a2uiClientDataModel?.surfaces, { [uuid(201)]: { fields: { location: '北门', rewardAmount: 10 } } })
  await button(page, '返回画布列表').click()
  await page.locator('.canvas').getByText('会话画布', { exact: true }).waitFor()
  assert.equal(await page.locator('.canvas [aria-current=true]').count(), 0)
  await message(page).fill('再试一次')
  await Promise.all([page.waitForResponse('**/runs/stream'), button(page, '发送').click()])
  assert.equal(runs[1].forwardedProps?.canvasRevisions, undefined)
  assert.equal(runs[1].forwardedProps?.a2uiClientDataModel, undefined)
})

browserTest('切换窄屏抽屉保留对话输入与编辑内容，关闭后可以重新打开编辑区', async page => {
  const state = detail({ title: '帮我准备一份图书馆代取快递的任务草稿', ...canvasState(canvas('东门', 1)) })
  await setup(page, state)
  await page.route(thread + '/canvases/' + uuid(201), route => {
    const change = route.request().postDataJSON()
    const saved = canvas(change.data?.fields.location ?? '北门', change.revision + (change.data ? 1 : 0), change.open)
    Object.assign(state, canvasState(saved))
    return canvasResult(route, saved)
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
  assert.equal(state.activeCanvas?.open, true)
})
