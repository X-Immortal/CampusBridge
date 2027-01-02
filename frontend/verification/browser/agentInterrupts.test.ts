import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { AgentSchema } from '@/api/agent'
import { browserTest, button } from './fixture'
import { detail, message, respond, setup, stream, threadId, url } from './agentFixture'

function waitingFor(question: AgentSchema<'QuestionCard'>) {
  return detail({
    executionState: 'waiting',
    timeline: [{ kind: 'question', itemId: 'question:' + question.questionId, status: 'pending', question }],
    pendingInterrupts: [{ interruptId: 'ask', reason: 'ask_user', message: '', question }]
  })
}

browserTest('恢复已中断的历史时收起上一轮的工具记录，继续执行单独计时', async page => {
  const turnStartedAt = '2027-01-02T11:39:26Z'
  const question = { questionId: 'q1', questions: [{ id: 'count', prompt: '需要几张照片？', multiple: false, allowFreeText: true }], createdAt: turnStartedAt }
  await setup(page, detail({ timeline: [
    { kind: 'message', role: 'user', itemId: 'message:user', content: '准备摄影任务', turnStartedAt },
    { kind: 'tool_call', itemId: 'call:ask', toolCallId: 'ask', name: 'ask_user', arguments: {}, turnStartedAt },
    { kind: 'question', itemId: 'question:q1', status: 'answered', question, turnStartedAt },
    { kind: 'form_reply', role: 'user', itemId: 'form_reply:1', questionId: 'q1', payload: { count: '6 张' }, turnStartedAt },
    { kind: 'tool_result', itemId: 'result:ask', toolCallId: 'ask', status: 'success', content: '{}', turnStartedAt },
    { kind: 'message', role: 'assistant', itemId: 'message:answer', content: '已拟好', durationMs: 12000, turnStartedAt: '2027-01-02T11:40:01Z' }
  ] }))
  await page.goto(url)
  await page.getByText('已工作 12 秒').waitFor()
  await page.getByText('6 张').waitFor()
  assert.equal(await page.getByText('已整理问题').count(), 0)
  await button(page, '工作过程').click()
  await page.getByText('已整理问题').waitFor()
})

browserTest('等待审批继续计时，最终回答折叠中间过程，重开后仍可展开查看办理结果', async page => {
  const start = Date.now()
  await page.clock.install({ time: start })
  const turnStartedAt = new Date(start).toISOString()
  const published = JSON.stringify({ id: uuid(44), uri: `cb://task/${uuid(44)}` })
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
      { kind: 'tool_result', itemId: 'result:p', toolCallId: 'publish', status: 'success', content: published, turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:answer', content: progress, turnStartedAt },
      { kind: 'message', role: 'assistant', itemId: 'message:answer:1', content, durationMs: 3_723_600, turnStartedAt }
    )
    const events = [
      { type: 'RUN_STARTED', ...run, metadata: { turnStartedAt } },
      { type: 'TOOL_CALL_RESULT', role: 'tool', toolCallId: 'publish', messageId: 'p', content: published, metadata: { status: 'success' } },
      { type: 'TEXT_MESSAGE_START', messageId: 'answer', role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'answer', delta: progress },
      { type: 'TEXT_MESSAGE_END', messageId: 'answer' },
      { type: 'TEXT_MESSAGE_START', messageId: 'answer:1', role: 'assistant' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'answer:1', delta: content },
      { type: 'TEXT_MESSAGE_END', messageId: 'answer:1' },
      { type: 'RUN_FINISHED', ...run, metadata: { finalAnswerId: 'answer:1', durationMs: 3_723_600 } }
    ]
    return route.fulfill({ contentType: 'text/event-stream', body: events.map(e => 'data: ' + JSON.stringify(e) + '\n\n').join('') })
  })
  await page.goto(url)
  await page.getByText('未读通知 3 条').waitFor()
  const firstTimer = page.locator('.transcript > .user:first-child + .timer')
  assert.equal(await firstTimer.count(), 1)
  await page.clock.pauseAt(start + 59_000)
  await page.getByText('已工作 59 秒', { exact: true }).waitFor()
  await page.clock.fastForward(1000)
  await page.getByText('已工作 1 分 0 秒', { exact: true }).waitFor()
  await page.clock.fastForward(59 * 60_000)
  await page.getByText('已工作 1 小时 0 分 0 秒', { exact: true }).waitFor()
  await page.clock.resume()
  await button(page, '同意').click()
  for (const reload of [false, true]) {
    if (reload) await page.reload()
    const toggle = button(page, '已工作 1 小时 2 分 3 秒')
    await toggle.waitFor()
    await page.getByText(content).waitFor()
    await page.getByText('时间改到下午。').waitFor()
    assert.equal(await firstTimer.count(), 1)
    assert.equal(await page.getByText('已同意', { exact: true }).count(), 0)
    const record = page.getByRole('link', { name: '查看任务' })
    assert.equal(await record.count(), 0)
    assert.equal(await toggle.getAttribute('aria-expanded'), 'false')
    assert.equal(await page.getByText('未读通知 3 条').count(), 0)
    assert.equal(await page.getByText('我先查一下通知。').count(), 0)
    assert.equal(await page.getByText(progress).count(), 0)
    await toggle.click()
    await record.waitFor()
    await page.getByText('已同意', { exact: true }).waitFor()
    await page.getByText('未读通知 3 条').waitFor()
    await page.getByText('我先查一下通知。').waitFor()
    await page.getByText(progress, { exact: true }).waitFor()
    assert.equal(await page.getByText(content).count(), 1)
    await toggle.click()
    assert.equal(await page.getByText('未读通知 3 条').count(), 0)
  }
})

browserTest('审批按业务引用定位已有任务，编辑时保留拟提交的标题', async page => {
  const target = { type: 'task' as const, taskId: uuid(144), label: '带包猫粮回三组团' }
  const cancel = { toolCallId: 'cancel', actionName: 'cancel_task', actionTitle: '取消任务',
    summary: { taskId: uuid(144) }, target, riskSummary: '结束招募。' }
  const edit = { toolCallId: 'edit', actionName: 'edit_task', actionTitle: '编辑招募中的任务',
    summary: { taskId: uuid(144), title: '带两包猫粮回三组团' }, target, riskSummary: '修改后重新检查内容。' }
  await setup(page, detail({
    executionState: 'waiting',
    pendingInterrupts: [cancel, edit].map(approval => ({
      interruptId: approval.toolCallId, reason: 'tool_approval', message: '', approval
    }))
  }))
  await page.goto(url)
  const card = page.getByRole('region', { name: '操作确认' })
  await button(page, '停止全部等待').waitFor()
  assert.equal(await message(page).getAttribute('placeholder'), '直接发消息将拒绝待确认操作…')
  const link = card.getByRole('link', { name: target.label })
  assert.equal(await link.getAttribute('href'), `/tasks/${uuid(144)}`)
  assert.equal(await link.getAttribute('target'), '_blank')
  assert.equal(await card.locator('.preview').count(), 0)
  await button(card, '下一项').click()
  await link.waitFor()
  await card.getByText(edit.summary.title, { exact: true }).waitFor()
  assert.equal(await card.getByText('任务编号').count(), 0)
})

browserTest('窄屏下逐项核对审批内容，拒绝只提交当前操作，决定可展开复查', async page => {
  await page.setViewportSize({ width: 375, height: 700 })
  const publish = { toolCallId: 'publish', actionName: 'publish_task', actionTitle: '发布任务',
    summary: { title: '代取快递' }, riskSummary: '将冻结 10 积分' }
  const content = '校园开放日的活动安排。'.repeat(20)
  const reply = { toolCallId: 'reply', actionName: 'reply_to_post', actionTitle: '回复社区帖子',
    summary: { content, postId: uuid(42), parentReplyId: uuid(12) }, riskSummary: '回复将公开展示。',
    target: { type: 'reply' as const, postId: uuid(42), replyId: uuid(12), label: '校园开放日 · 回复 #12' } }
  await setup(page, detail({
    executionState: 'waiting',
    pendingInterrupts: [publish, reply].map(approval => ({
      interruptId: 'confirm-' + approval.toolCallId, reason: 'tool_approval', message: '', approval
    }))
  }))
  const calls: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    const input = route.request().postDataJSON()
    calls.push(input)
    return respond(route, [{ type: 'RUN_FINISHED', threadId, runId: input.runId,
      outcome: { type: 'interrupt', interrupts: [{ id: 'confirm-publish', reason: 'tool_approval',
        metadata: { ...publish, allowedDecisions: ['reject'] } }] } }], false)
  })
  await page.goto(url)
  const card = page.getByRole('region', { name: '操作确认' })
  await card.getByText('允许助手发布任务「代取快递」吗？').waitFor()
  assert.equal(await card.getByRole('link').count(), 0)
  await card.getByText('将冻结 10 积分').waitFor()
  await button(card, '下一项').click()
  await card.getByText('回复将公开展示。').waitFor()
  assert.equal(await card.getByRole('link').getAttribute('href'), `/posts/${uuid(42)}?reply=${uuid(12)}`)
  assert.equal(await card.getByText('回复对象').count(), 0)
  await button(card, '展开全部').click()
  await card.getByText(content, { exact: true }).waitFor()
  assert.equal(await card.evaluate(el => el.scrollWidth > el.clientWidth), false)
  await button(card, '拒绝').click()
  await card.getByText('将冻结 10 积分').waitFor()
  assert.equal(await button(card, '同意').count(), 0)
  assert.equal(await button(card, '下一项').count(), 0)
  assert.deepEqual(calls.map(input => input.resume), [
    [{ interruptId: 'confirm-reply', status: 'resolved', payload: { type: 'reject' } }]
  ])
  const decision = page.locator('.decision')
  assert.equal(await decision.getByText(content).isVisible(), false)
  await decision.getByText('已拒绝').click()
  assert.equal(await decision.getByRole('link', { name: reply.target.label }).getAttribute('href'), `/posts/${uuid(42)}?reply=${uuid(12)}`)
  await decision.getByText(content, { exact: true }).waitFor()
})

browserTest('同轮独立卡片按各自的中断提交，单选点选即发，多选保留补充文字', async page => {
  const cards: AgentSchema<'QuestionCard'>[] = ['first', 'second'].map((id, i) => ({
    questionId: id, createdAt: '', questions: [
      { id: 'place', prompt: i ? '能去哪些地方？' : '首选地点？', multiple: !!i, allowFreeText: true, options: ['图书馆', '操场'] }
    ]
  }))
  const turnStartedAt = new Date().toISOString()
  await setup(page, detail({
    executionState: 'waiting', turnStartedAt,
    timeline: cards.map(question => ({ kind: 'question', itemId: 'question:' + question.questionId, turnStartedAt, status: 'pending', question })),
    pendingInterrupts: cards.map(question => ({ interruptId: question.questionId, reason: 'ask_user', message: '', question }))
  }))
  const calls: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    const input = route.request().postDataJSON()
    calls.push(input)
    if (calls.length === 1) {
      return respond(route, [{ type: 'RUN_FINISHED', threadId, runId: input.runId,
        outcome: { type: 'interrupt', interrupts: [{ id: 'first', reason: 'ask_user', metadata: cards[0] }] } }], false)
    }
    return respond(route)
  })
  await page.goto(url)
  const card = page.locator('.question')
  await card.getByText('单选', { exact: true }).waitFor()
  await card.getByRole('textbox').fill('教学楼')
  await button(page, '回答问题').click()
  await card.getByText('多选', { exact: true }).waitFor()
  await button(card, '图书馆').click()
  await card.getByRole('textbox').fill('食堂')
  await button(card, '发送').click()
  await page.locator('article').getByText('图书馆、食堂').waitFor()
  assert.equal(await card.getByRole('textbox').inputValue(), '教学楼')
  await button(card, '操场').click()
  await page.locator('article').getByText('操场').waitFor()
  assert.equal(await page.locator('.user .bubble').last().innerText(), '首选地点？\n操场')
  assert.deepEqual(calls.map(input => input.resume), [
    [{ interruptId: 'second', status: 'resolved', payload: { place: ['图书馆', '食堂'] } }],
    [{ interruptId: 'first', status: 'resolved', payload: { place: '操场' } }]
  ])
})

browserTest('审批时直接发消息，受理后在原话前逐项显示拒绝并跳过待答问题', async page => {
  const question = { questionId: 'site', createdAt: '', questions: [
    { id: 'site', prompt: '在哪个校区？', multiple: false, allowFreeText: true }
  ] }
  const approval = { actionName: 'cancel_task', actionTitle: '取消任务', toolCallId: 'cancel',
    summary: { taskId: uuid(144) }, riskSummary: '结束招募。' }
  const second = { actionName: 'publish_task', actionTitle: '发布任务', toolCallId: 'publish',
    summary: { title: '带饭' }, riskSummary: '冻结积分。' }
  await setup(page, detail({
    executionState: 'waiting',
    timeline: [{ kind: 'question', itemId: 'question:site', status: 'pending', question }],
    pendingInterrupts: [
      { interruptId: 'one', reason: 'tool_approval', message: '', approval },
      { interruptId: 'two', reason: 'tool_approval', message: '', approval: second },
      { interruptId: 'ask', reason: 'ask_user', message: '', question }
    ]
  }))
  const calls: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    calls.push(route.request().postDataJSON())
    if (calls.length === 1) return route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '未受理' } })
    return respond(route)
  })
  await page.goto(url)
  await button(page, '查看待确认操作（2）').click()
  const card = page.getByRole('region', { name: '操作确认' })
  await button(card, '下一项').click()
  const text = '先别动，查一下余额'
  await message(page).fill(text)
  await button(page.locator('.composer'), '发送').click()
  await page.getByText('未受理', { exact: true }).waitFor()
  assert.equal(await message(page).textContent(), text)
  await card.getByText('冻结积分。').waitFor()
  assert.equal(await page.locator('.decision').count(), 0)
  await message(page).press('Enter')
  await page.getByText('已跳过').waitFor()
  assert.equal(await card.count(), 0)
  assert.deepEqual((await page.locator('.decision summary').allInnerTexts()).map(s => s.replace(/\s/g, '')),
    ['已拒绝取消任务', '已拒绝发布任务'])
  assert.equal(await page.locator('.decision ~ article').getByText(text).count(), 1)
  assert.equal(calls.length, 2)
  assert.equal(calls[1].messages[0].content, text)
  assert.ok(!calls[1].resume)
})

browserTest('等待提问时可直接发消息，拒收保留卡片和草稿，受理后只显示一次原话', async page => {
  const question: AgentSchema<'QuestionCard'> = { questionId: 'site', createdAt: '', questions: [
    { id: 'place', prompt: '在哪个校区？', multiple: false, allowFreeText: true, options: ['鼓楼', '仙林'] }
  ] }
  await setup(page, waitingFor(question))
  const calls: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    calls.push(route.request().postDataJSON())
    if (calls.length === 1) return route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '测试拒收' } })
    return respond(route)
  })
  await page.goto(url)
  const card = page.locator('.question')
  const composer = page.locator('.composer')
  await button(composer, '停止全部等待').waitFor()
  await card.getByRole('textbox').fill('鼓楼附近')
  const text = '换个方向，帮我看看帖子'
  await message(page).fill(text)
  await button(composer, '发送').click()
  await page.getByText('测试拒收').waitFor()
  assert.equal(await message(page).textContent(), text)
  assert.equal(await card.getByRole('textbox').inputValue(), '鼓楼附近')
  await message(page).press('Enter')
  await page.getByText('已跳过').waitFor()
  assert.equal(await card.count(), 0)
  assert.equal(await page.locator('article').getByText(text).count(), 1)
  assert.equal(calls.length, 2)
  assert.equal(calls[1].messages[0].content, text)
  assert.ok(!calls[1].resume && !calls[1].forwardedProps?.userAction)
})

browserTest('同步提问逐题作答，收起保留选择，跳过的题不提交', async page => {
  const question: AgentSchema<'QuestionCard'> = { questionId: 'task', createdAt: '', questions: [
    { id: 'type', prompt: '需要什么帮助？', multiple: false, allowFreeText: true, options: ['取快递', '搬书'] },
    { id: 'place', prompt: '在哪个校区？', multiple: false, allowFreeText: false, options: ['鼓楼', '仙林'] },
    { id: 'time', prompt: '希望何时完成？', multiple: false, allowFreeText: true }
  ] }
  await setup(page, waitingFor(question))
  const requests: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    requests.push(route.request().postDataJSON())
    return respond(route)
  })
  await page.setViewportSize({ width: 390, height: 780 })
  await page.goto(url)
  const card = page.locator('.question')
  await card.waitFor()
  const rect = (await card.boundingBox())!
  const composer = (await page.locator('.composer').boundingBox())!
  assert.equal(rect.width, composer.width)
  assert.ok(rect.y + rect.height <= composer.y)
  assert.ok(await button(card, '下一步').isDisabled())
  await button(card, '取快递').click()
  await button(card, '仙林').waitFor()
  assert.equal(await button(card, '下一步').count(), 0)
  await button(card, '上一题').click()
  assert.equal(await button(card, '取快递').getAttribute('aria-pressed'), 'true')
  await card.getByRole('textbox').fill('取资料')
  assert.equal(await button(card, '取快递').getAttribute('aria-pressed'), 'false')
  await button(card, '下一步').click()
  assert.equal(await card.getByRole('textbox').count(), 0)
  await button(card, '仙林').click()
  await card.getByRole('textbox', { name: '希望何时完成？' }).waitFor()
  await button(card, '上一题').click()
  await button(card, '收起问题').click()
  await button(page, '回答问题').click()
  assert.equal(await button(card, '仙林').getAttribute('aria-pressed'), 'true')
  await button(card, '跳过').click()
  assert.equal(await card.locator('small').count(), 0)
  assert.equal(await button(card, '跳过').count(), 0)
  await card.getByRole('textbox').fill('明天下午')
  await button(card, '上一题').click()
  assert.equal(await button(card, '仙林').getAttribute('aria-pressed'), 'false')
  await button(card, '下一题').click()
  assert.equal(await card.getByRole('textbox').inputValue(), '明天下午')
  assert.equal(requests.length, 0)
  await button(card, '发送').click()
  await card.waitFor({ state: 'hidden' })
  assert.deepEqual(requests.map(input => input.resume), [
    [{ interruptId: 'ask', status: 'resolved', payload: { type: '取资料', time: '明天下午' } }]
  ])
  assert.equal(await button(page, '回答问题').count(), 0)
  const bubble = page.locator('.user .bubble')
  assert.equal(await bubble.innerText(), '需要什么帮助？\n取资料\n希望何时完成？\n明天下午')
  assert.ok(await bubble.evaluate(el => el.scrollWidth <= el.clientWidth))
})

browserTest('多题末题单选可改选或跳过，确认发送后才提交已答内容', async page => {
  const question: AgentSchema<'QuestionCard'> = { questionId: 'task', createdAt: '', questions: [
    { id: 'type', prompt: '需要什么帮助？', multiple: false, allowFreeText: false, options: ['取快递', '搬书'] },
    { id: 'place', prompt: '在哪个校区？', multiple: false, allowFreeText: false, options: ['鼓楼', '仙林'] }
  ] }
  await setup(page, waitingFor(question))
  const requests: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    requests.push(route.request().postDataJSON())
    return respond(route)
  })
  await page.goto(url)
  const card = page.locator('.question')
  await button(card, '搬书').click()
  await button(card, '鼓楼').click()
  await button(card, '跳过').click()
  assert.equal(await button(card, '鼓楼').getAttribute('aria-pressed'), 'false')
  assert.ok(await button(card, '发送').isEnabled())
  await button(card, '仙林').click()
  assert.equal(await button(card, '仙林').getAttribute('aria-pressed'), 'true')
  assert.equal(requests.length, 0)
  await button(card, '发送').click()
  await card.waitFor({ state: 'hidden' })
  assert.deepEqual(requests.map(input => input.resume), [
    [{ interruptId: 'ask', status: 'resolved', payload: { type: '搬书', place: '仙林' } }]
  ])
})

browserTest('独立单题卡点选单选项直接发送，气泡在答案上方引用原题', async page => {
  const question: AgentSchema<'QuestionCard'> = { questionId: 'site', createdAt: '', questions: [
    { id: 'place', prompt: '在哪个校区？', multiple: false, allowFreeText: false, options: ['鼓楼', '仙林'] }
  ] }
  await setup(page, waitingFor(question))
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const request = page.waitForRequest(stream)
  await button(page.locator('.question'), '鼓楼').click()
  await page.locator('.user .bubble').getByText('鼓楼', { exact: true }).waitFor()
  assert.equal(await page.locator('.user .bubble').innerText(), '在哪个校区？\n鼓楼')
  assert.deepEqual((await request).postDataJSON().resume, [
    { interruptId: 'ask', status: 'resolved', payload: { place: '鼓楼' } }
  ])
})

browserTest('跳过同步提问只结束当前卡片，不发送草稿或取消其他等待', async page => {
  const first: AgentSchema<'QuestionCard'> = { questionId: 'task', createdAt: '', questions: [
    { id: 'type', prompt: '需要什么帮助？', multiple: false, allowFreeText: true },
    { id: 'time', prompt: '什么时间方便？', multiple: false, allowFreeText: true }
  ] }
  const second = { ...first, questionId: 'site', questions: [
    { id: 'place', prompt: '在哪个校区？', multiple: false, allowFreeText: true }
  ] }
  const state = detail({
    executionState: 'waiting',
    timeline: [first, second].map(question => ({ kind: 'question', itemId: 'question:' + question.questionId, status: 'pending', question })),
    pendingInterrupts: [first, second].map(question => ({ interruptId: 'ask-' + question.questionId, reason: 'ask_user', message: '', question }))
  })
  await setup(page, state)
  const requests: AgentSchema<'StreamInput'>[] = []
  await page.route(stream, route => {
    const input = route.request().postDataJSON()
    requests.push(input)
    const item = state.timeline[requests.length - 1]
    if (item.kind === 'question') item.status = 'cancelled'
    state.pendingInterrupts.shift()
    if (requests.length === 1) {
      return respond(route, [{ type: 'RUN_FINISHED', threadId, runId: input.runId, outcome: {
        type: 'interrupt', interrupts: [{ id: 'ask-site', reason: 'ask_user', metadata: second }]
      } }], false)
    }
    state.executionState = 'idle'
    return respond(route, [
      { type: 'TEXT_MESSAGE_START', role: 'assistant', messageId: 'next' },
      { type: 'TEXT_MESSAGE_CONTENT', messageId: 'next', delta: '先整理已知信息。' },
      { type: 'TEXT_MESSAGE_END', messageId: 'next' }
    ])
  })
  await page.goto(url)
  const card = page.locator('.question')
  await card.getByRole('textbox').fill('不提交的内容')
  assert.equal(await button(card, '全部跳过').count(), 0)
  await button(card, '跳过').click()
  await card.getByRole('textbox', { name: '什么时间方便？' }).waitFor()
  assert.equal(requests.length, 0)
  await button(card, '跳过').click()
  await card.getByText('在哪个校区？').waitFor()
  await button(card, '跳过').click()
  await page.getByText('先整理已知信息。').waitFor()
  assert.deepEqual(requests.map(r => r.resume), [
    [{ interruptId: 'ask-task', status: 'cancelled' }],
    [{ interruptId: 'ask-site', status: 'cancelled' }]
  ])
  assert.ok(requests.every(r => !r.messages.length && !r.forwardedProps))
  for (const reload of [false, true]) {
    if (reload) await page.reload()
    await page.getByText('已跳过').nth(1).waitFor()
    assert.equal(await page.locator('.user .bubble').count(), 0)
    assert.equal(await button(page, '回答问题').count(), 0)
  }
})
