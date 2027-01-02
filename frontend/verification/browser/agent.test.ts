import assert from 'node:assert/strict'
import { createServer, type ServerResponse } from 'node:http'
import { once } from 'node:events'
import type { Route } from 'playwright'
import type { AgentSchema, TimelineItem } from '@/api/agent'
import { browserTest, button, image, result, token } from './fixture'
import { api, canvas, canvasState, detail, message, respond, setup, stream, thread, threadId, url } from './agentFixture'

const header = (route: Route) => route.request().headers()['x-window-id']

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
  assert.equal(await other.locator('.notice').count(), 1)
  assert.equal(await other.locator('.activity').count(), 0)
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
  await page.getByText('等待答复', { exact: true }).waitFor()
  assert.equal(await page.getByText('等待确认', { exact: true }).count(), 0)
  assert.equal(await message(page).textContent(), '还需要纸袋')
  await page.locator('.composer [data-tip="发送将拒绝操作并跳过提问"]').waitFor()
  await message(page).fill('')
  await button(page, '停止全部等待').waitFor()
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
  await button(other, '查看待确认操作（1）').click()
  await other.getByText('将冻结 10 积分').waitFor()
  assert.equal(await other.locator('.question').count(), 0)
  await button(other, '回答问题').click()
  assert.equal(await other.locator('.approval').count(), 0)
  assert.equal(await other.getByRole('textbox', { name: '送到哪里？' }).inputValue(), '北门')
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
  assert.equal(await page.getByText('等待重新加载').count(), 0)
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
  assert.equal(await page.getByText('等待重新加载').count(), 0)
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

browserTest('两个窗口同步执行权，停止后保留输出并可继续，收尾时停止仍正常结束', async page => {
  const state = detail(canvasState(canvas('东门', 1)))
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
    await page.getByText('正在思考', { exact: true }).waitFor()
    await page.locator('.history [aria-label="执行中"]').waitFor()
    const elapsed = page.locator('.timer').first()
    const initial = await elapsed.innerText()
    await page.getByText(initial, { exact: true }).waitFor({ state: 'hidden' })
    await other.getByText('其他窗口正在执行').waitFor()
    assert.ok(await message(other).isEditable())
    assert.ok(await button(other, '发送').isDisabled())
    for (const window of [page, other]) assert.ok(await window.locator('.canvas a2ui-surface').evaluate(el => el.hasAttribute('inert')))
    await button(page, '停止').click()
    await page.locator('.transcript').getByText('已停止', { exact: true }).waitFor()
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
