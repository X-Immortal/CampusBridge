import assert from 'node:assert/strict'
import type { AgentSchema, TimelineItem } from '@/api/agent'
import { taskDetail } from '../fixtures'
import { browserTest, button, image, post, result, token } from './fixture'
import { api, detail, message, respond, setup, stream, thread, threadId, url } from './agentFixture'

browserTest('慢加载时先显示占位，历史消息加载失败后在原处重试', async page => {
  const state = detail({ timeline: [{ kind: 'message', role: 'user', itemId: 'last', content: '最近的消息' }],
    hasMore: true, nextBefore: 'last' })
  let release!: () => void
  const waiting = new Promise<void>(resolve => { release = resolve })
  await page.route(api + '/threads?*', async route => {
    await waiting
    return result(route, { items: [state], page: 1, hasMore: false })
  })
  await page.route(thread + '?*', async route => {
    await waiting
    return result(route, state)
  })
  let first = true
  await page.route(thread + '?before=*', route => {
    if (first) {
      first = false
      return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '历史消息读取失败' } })
    }
    return result(route, { timeline: [{ kind: 'message', role: 'user', itemId: 'first', content: '更早的消息' }],
      hasMore: false, nextBefore: null })
  })
  await page.goto(url)
  await page.locator('.history .el-skeleton').waitFor()
  await page.locator('.conversation .el-skeleton').waitFor()
  assert.equal(await page.locator('.conversation h1').innerText(), '')
  release()
  await page.getByText('最近的消息').waitFor()
  await button(page, '查看更早的消息').click()
  const earlier = page.locator('.earlier')
  await earlier.getByText('历史消息读取失败').waitFor()
  assert.equal(await page.locator('.conversation > .notice').count(), 0)
  await button(earlier, '重试').click()
  await page.getByText('更早的消息').waitFor()
  assert.equal(await earlier.count(), 0)
})

browserTest('助手正文按对象类型展示业务引用，流式消息和历史使用相同的详情入口', async page => {
  const state = detail()
  const links = [
    ['搬书', 'task/3', '/tasks/3'], ['取件草稿', 'draft/9', '/workspace/drafts/9'],
    ['猫咪帖子', 'post/134', '/posts/134'], ['小林', 'user/4', '/users/4'],
    ['图书馆门口', 'reply/134/21', '/posts/134?reply=21'], ['小赵的申请', 'application/3/12', '/tasks/3?application=12'],
    ['送达照片', 'proof/3/13', '/tasks/3?proof=13'], ['时间冲突', 'negotiation/3/14', '/tasks/3?negotiation=14']
  ]
  const content = '可以看看' + links.map(([name, path]) => '[' + name + '](cb://' + path + ')').join('、')
    + '，还有[取件提醒](cb://notification/7)。\n\n[缺少帖子](cb://reply/21) [无效](cb://task/0) [未知](cb://other/1)'
    + ' [超出范围](cb://user/9007199254740993) [多余参数](cb://post/2/3) [官网](https://example.org/)'
  await setup(page, state)
  await page.route('**/api/v1/notifications/7', route => result(route, { title: '取件提醒', content: '明早九点取件' }))
  await page.route(stream, route => {
    const messageId = 'reply'
    state.timeline = [{ kind: 'message', role: 'assistant', itemId: 'message:' + messageId, content }]
    return respond(route, [
      { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
      ...content.match(/[\s\S]{1,7}/g)!.map(delta => ({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta })),
      { type: 'TEXT_MESSAGE_END', messageId }
    ])
  })
  await page.goto(url)
  await message(page).fill('查看记录')
  await button(page, '发送').click()
  const answer = page.locator('article.assistant')
  for (const reload of [false, true]) {
    if (reload) await page.reload()
    await answer.locator('a[href="https://example.org/"]').waitFor()
    for (const [name, , href] of links) {
      assert.equal(await answer.getByRole('link', { name, exact: true }).getAttribute('href'), href)
    }
    assert.equal(await answer.locator('a').count(), links.length + 1)
    assert.doesNotMatch(await answer.innerText(), /cb:|134|9007199254740993/)
    assert.equal(await answer.getByRole('link', { name: '猫咪帖子' }).getAttribute('target'), '_blank')
  }
  const website = answer.locator('a[href="https://example.org/"]')
  const postLink = answer.getByRole('link', { name: '猫咪帖子' })
  for (const link of [website, postLink]) {
    assert.equal(await link.evaluate(el => getComputedStyle(el).textDecorationLine), 'none')
    await link.hover()
    assert.equal(await link.evaluate(el => !!el.closest('[title], [data-tip]')), false)
    assert.equal(await link.evaluate(el => getComputedStyle(el).textDecorationStyle), 'dashed')
  }
  await answer.getByRole('button', { name: '取件提醒' }).click()
  await page.getByRole('dialog', { name: '通知详情' }).getByText('明早九点取件').waitFor()
})

browserTest('中断时尚未写完的引用只显示名称，代码里的链接保持原文', async page => {
  const content = '示例 `[帖子](cb://post/1)`，你可以看看[代领包裹](cb://task/123'
  await setup(page, detail({ canContinue: true, timeline: [{ kind: 'message', role: 'assistant', itemId: 'message:partial', content }] }))
  await page.goto(url)
  const answer = page.locator('article.assistant')
  await answer.locator('code').waitFor()
  assert.equal(await answer.textContent(), '示例 [帖子](cb://post/1)，你可以看看代领包裹')
  assert.equal(await answer.locator('a').count(), 0)
})

browserTest('翻看早期记录时保留阅读位置，助手正文按屏宽打开业务链接，转义原始 HTML', async page => {
  const content = '比较这两条任务。\n\n|地点|报酬|\n|---|---|\n|仙林|10|\n|鼓楼|5|\n\n[查看任务](/tasks/1)\n\n<img src=x>\n\n```js\nconst n = 3'
  const rows = (first: number, count: number): TimelineItem[] => Array.from({ length: count }, (_, i) => ({
    kind: 'message', role: 'user', content: '这是第 ' + (first + i) + ' 条消息', itemId: 'message:' + (first + i)
  }))
  const state = detail({
    hasMore: true, nextBefore: 'message:11', timeline: [
      ...rows(11, 4), { kind: 'message', role: 'assistant', itemId: 'message:15', content }, ...rows(16, 14)
    ]
  })
  await setup(page, state)
  await page.context().route('**/api/v1/tasks/1', route => result(route, taskDetail()))
  await page.route(thread + '?before=*', route => {
    assert.equal(new URL(route.request().url()).searchParams.get('before'), 'message:11')
    return result(route, { timeline: rows(1, 10), hasMore: false, nextBefore: null })
  })
  await page.goto(url)
  const answer = page.locator('article.assistant')
  await answer.getByText('<img src=x>').waitFor()
  assert.equal(await answer.locator('img[src=x]').count(), 0)
  assert.equal(await answer.locator('tbody tr').count(), 2)
  await answer.getByText(/const n = 3/).first().waitFor()
  const link = answer.locator('a', { hasText: '查看任务' })
  const [task] = await Promise.all([page.context().waitForEvent('page'), link.click()])
  await task.waitForURL('**/tasks/1')
  await task.close()
  await page.setViewportSize({ width: 375, height: 812 })
  const scroll = page.locator('.timeline .scroll')
  await scroll.evaluate(el => { el.scrollTop = 0 })
  await button(page, '回到最新').waitFor()
  const row = page.getByText('这是第 11 条消息', { exact: true })
  const before = (await row.boundingBox())!.y
  await button(page, '查看更早的消息').click()
  await page.getByText('这是第 1 条消息', { exact: true }).waitFor()
  assert.ok(Math.abs((await row.boundingBox())!.y - before) < 2)
  await message(page).fill('两项任务哪个更近？')
  await link.scrollIntoViewIfNeeded()
  const reading = (await link.boundingBox())!.y
  await link.click()
  await page.waitForURL('**/tasks/1')
  await page.goBack()
  await link.waitFor()
  assert.equal(await message(page).textContent(), '两项任务哪个更近？')
  await page.waitForFunction(y => {
    const link = document.querySelector('.assistant a')
    return link && Math.abs(link.getBoundingClientRect().top - y) < 2
  }, reading)
  await button(page, '回到最新').click()
  await page.waitForFunction(() => {
    const el = document.querySelector('.timeline .scroll')!
    return el.scrollHeight - el.scrollTop - el.clientHeight < 2
  })
})

browserTest('实时查询与历史回看都只显示搜索摘要、帖子链接和一条图片回执', async page => {
  const calls = [
    { name: 'search_community_posts', args: { keyword: '自习' }, data: { items: [post], page: 1, size: 20, total: 181 } },
    { name: 'get_post_detail', args: { postId: post.id }, data: { post, likedByCurrentUser: false, markedByCurrentUser: true } },
    { name: 'read_post_image', args: { postId: post.id, fileId: 17 }, data: { message: '已查看帖子图片', postId: post.id, fileId: 17, uri: 'cb://post/' + post.id + '/image/17' } },
    { name: 'get_unread_count', args: {}, data: { social: 0, system: 0, task: 0, unreadCount: 0 } }
  ]
  const state = detail()
  await setup(page, state)
  await page.route(stream, route => respond(route, calls.flatMap(({ name, args, data }, index) => {
    const toolCallId = String(index)
    const content = JSON.stringify(data)
    state.timeline.push(
      { kind: 'tool_call', itemId: 'call:' + index, toolCallId, name, arguments: args },
      { kind: 'tool_result', itemId: 'result:' + index, toolCallId, content, status: 'success' }
    )
    return [
      { type: 'TOOL_CALL_START', toolCallId, toolCallName: name },
      { type: 'TOOL_CALL_ARGS', toolCallId, delta: JSON.stringify(args) },
      { type: 'TOOL_CALL_END', toolCallId },
      { type: 'TOOL_CALL_RESULT', toolCallId, messageId: 'result' + index, role: 'tool', content, metadata: { status: 'success' } }
    ]
  })))
  await page.goto(url)
  await message(page).fill('找找自习帖，顺便查一下未读通知')
  await button(page, '发送').click()
  const timeline = page.locator('.transcript')
  for (const width of [1280, 375]) {
    if (width === 375) {
      await page.setViewportSize({ width, height: 812 })
      await page.reload()
    }
    await timeline.getByText('未读通知 0 条').waitFor()
    await timeline.getByText('搜索帖子「自习」 · 共 181 条').waitFor()
    assert.equal(await timeline.getByRole('link', { name: post.title }).getAttribute('href'), '/posts/1')
    assert.equal(await timeline.getByText(/已查看帖子图片/).count(), 1)
    assert.equal(await button(page, '查看原图').count(), 1)
    assert.equal(await timeline.locator('details, dl').count(), 0)
    assert.doesNotMatch(await timeline.innerText(), /页码|每页条数|likedByCurrentUser|markedByCurrentUser|unreadCount|文件编号/)
    assert.ok(await timeline.evaluate(el => el.scrollWidth <= el.clientWidth))
  }
})

browserTest('审批按业务引用定位已有任务，编辑时保留拟提交的标题', async page => {
  const target = { type: 'task' as const, taskId: 144, label: '带包猫粮回三组团' }
  const cancel = { toolCallId: 'cancel', actionName: 'cancel_task', actionTitle: '取消任务',
    summary: { taskId: 144 }, target, riskSummary: '结束招募。' }
  const edit = { toolCallId: 'edit', actionName: 'edit_task', actionTitle: '编辑招募中的任务',
    summary: { taskId: 144, title: '带两包猫粮回三组团' }, target, riskSummary: '修改后重新检查内容。' }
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
  assert.equal(await link.getAttribute('href'), '/tasks/144')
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
    summary: { content, postId: 42, parentReplyId: 12 }, riskSummary: '回复将公开展示。',
    target: { type: 'reply' as const, postId: 42, replyId: 12, label: '校园开放日 · 回复 #12' } }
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
  assert.equal(await card.getByRole('link').getAttribute('href'), '/posts/42?reply=12')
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
  assert.equal(await decision.getByRole('link', { name: reply.target.label }).getAttribute('href'), '/posts/42?reply=12')
  await decision.getByText(content, { exact: true }).waitFor()
})

browserTest('业务图片在助手正文中可内嵌或点击查看，流式和历史均按当前权限取图', async page => {
  const state = detail()
  await setup(page, state)
  const content = '![校园猫咪](cb://post/73/image/7)\n\n[查看猫咪原图](cb://post/73/image/7)\n\n'
    + '![越界](cb://post/73/image/9007199254740993) ![无效](cb://post/73/image/0) [多余路径](cb://user/9/avatar/a)'
  const requested: string[] = []
  await page.route('**/api/v1/posts/73/images/*', route => {
    requested.push(route.request().url().split('/').pop()! + ' ' + route.request().headers().authorization)
    return requested.length <= 2 ? route.fulfill({ contentType: 'image/png', body: image })
      : route.fulfill({ status: 403, json: { code: 'FORBIDDEN', message: '无权访问' } })
  })
  await page.route(stream, route => {
    const messageId = 'photo'
    state.timeline = [{ kind: 'message', role: 'assistant', itemId: 'message:' + messageId, content }]
    return respond(route, [
      { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
      ...content.match(/[\s\S]{1,5}/g)!.map(delta => ({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta })),
      { type: 'TEXT_MESSAGE_END', messageId }
    ])
  })
  await page.goto(url)
  await message(page).fill('给我看一下这张图')
  await button(page, '发送').click()
  const answer = page.locator('article.assistant')
  await answer.getByRole('img', { name: '校园猫咪' }).waitFor()
  await answer.getByText('多余路径', { exact: true }).waitFor()
  assert.doesNotMatch(await answer.innerText(), /cb:\/\//)
  assert.deepEqual(requested, ['7 Bearer ' + token])
  await button(answer, '查看猫咪原图').click()
  await page.getByRole('dialog').getByRole('img', { name: '查看猫咪原图' }).waitFor()
  await page.reload()
  await answer.getByText('图片不可用').waitFor()
  assert.deepEqual(requested, Array(3).fill('7 Bearer ' + token))
})

browserTest('已同意的调用单独展示不确定结果，只有查看原图时才请求受保护的业务图片', async page => {
  const approval = { toolCallId: 'save', actionName: 'publish_task', actionTitle: '发布任务', summary: { title: '代取快递' }, riskSummary: '将冻结 10 积分' }
  const state = detail({ timeline: [
    { kind: 'tool_call', itemId: 'call:save', toolCallId: 'save', name: 'publish_task', arguments: {} },
    { kind: 'decision', itemId: 'decision:saved', decision: 'approve', toolCallId: 'save', approval },
    { kind: 'tool_result', itemId: 'result:saved', toolCallId: 'save', status: 'error', content: JSON.stringify({ outcome: 'unknown' }) },
    { kind: 'tool_call', itemId: 'call:image', toolCallId: 'image', name: 'read_completion_image', arguments: {} },
    { kind: 'tool_result', itemId: 'result:image', toolCallId: 'image', status: 'success',
      content: JSON.stringify({ message: '已查看交付凭证图片', taskId: 1, proofId: 52, fileId: 17, uri: 'cb://proof/1/52/image/17' }) }
  ] })
  await setup(page, state)
  const auth: string[] = []
  await page.route('**/api/v1/tasks/1/completion/52/images/17', route => {
    auth.push(route.request().headers().authorization)
    return route.fulfill({ status: 403, json: { code: 'FORBIDDEN', message: '无权访问' } })
  })
  await page.goto(url)
  await page.getByText('已同意', { exact: true }).waitFor()
  await page.getByText(/操作可能已生效/).waitFor()
  assert.equal(await page.getByRole('link', { name: '查看业务记录' }).getAttribute('href'), '/workspace/tasks')
  assert.equal(auth.length, 0)
  await button(page, '查看原图').click()
  await page.getByText('图片不可用').waitFor()
  assert.deepEqual(auth, ['Bearer ' + token])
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
    summary: { taskId: 144 }, riskSummary: '结束招募。' }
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
  await setup(page, detail({
    executionState: 'waiting',
    timeline: [{ kind: 'question', itemId: 'question:site', status: 'pending', question }],
    pendingInterrupts: [{ interruptId: 'ask', reason: 'ask_user', message: '', question }]
  }))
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
  await setup(page, detail({
    executionState: 'waiting',
    timeline: [{ kind: 'question', itemId: 'question:task', status: 'pending', question }],
    pendingInterrupts: [{ interruptId: 'ask', reason: 'ask_user', message: '', question }]
  }))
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
  await setup(page, detail({
    executionState: 'waiting',
    timeline: [{ kind: 'question', itemId: 'question:task', status: 'pending', question }],
    pendingInterrupts: [{ interruptId: 'ask', reason: 'ask_user', message: '', question }]
  }))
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
  await setup(page, detail({
    executionState: 'waiting',
    timeline: [{ kind: 'question', itemId: 'question:site', status: 'pending', question }],
    pendingInterrupts: [{ interruptId: 'ask', reason: 'ask_user', message: '', question }]
  }))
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

browserTest('确认方式随首条消息创建会话，切换模式只更新当前会话，新对话仍默认逐项确认', async page => {
  const state = detail()
  await setup(page, state)
  const writes: unknown[] = []
  await page.route(api + '/threads?*', route => result(route, { items: writes.length ? [state] : [], page: 1, hasMore: false }))
  await page.route(api + '/threads', route => {
    const data = route.request().postDataJSON()
    writes.push(data)
    Object.assign(state, data)
    return result(route, state)
  })
  await page.route(stream, route => respond(route))
  await page.route(thread, route => {
    const data = route.request().postDataJSON()
    writes.push(data)
    Object.assign(state, data)
    return result(route, state)
  })
  await page.goto('/workspace/agent')
  const mode = page.getByRole('button', { name: /^操作确认方式/ })
  await mode.getByText('逐项确认').waitFor()
  await mode.click()
  await page.getByRole('menuitem', { name: /直接办理/ }).click()
  await mode.getByText('直接办理').waitFor()
  assert.equal(writes.length, 0)
  await message(page).fill('查询任务')
  await message(page).press('Enter')
  await page.waitForURL('**' + url)
  await mode.getByText('直接办理').waitFor()
  assert.deepEqual(writes, [{ confirmImportantActions: false }])
  await page.getByRole('link', { name: '新建对话' }).click()
  await mode.getByText('逐项确认').waitFor()
  await page.getByRole('link', { name: '校园互助' }).click()
  await mode.getByText('直接办理').waitFor()
  await mode.click()
  await page.getByRole('menuitem', { name: /直接办理/ }).click()
  await mode.click()
  await page.getByRole('menuitem', { name: /逐项确认/ }).click()
  await mode.getByText('逐项确认').waitFor()
  assert.deepEqual(writes, [{ confirmImportantActions: false }, { confirmImportantActions: true }])
})

browserTest('助手设置只保存变更项，取消清空不删除记忆，关闭记忆后仍可清空', async page => {
  await setup(page, detail())
  const settings = { memoryEnabled: true }
  const changes: Partial<typeof settings>[] = []
  let clears = 0
  await page.route(api + '/settings', route => {
    if (route.request().method() === 'PATCH') {
      const body = route.request().postDataJSON()
      changes.push(body)
      Object.assign(settings, body)
    }
    return result(route, settings)
  })
  await page.route(api + '/memories', route => {
    if (route.request().method() === 'DELETE') clears++
    return result(route, null)
  })
  await page.goto('/workspace/agent')
  await button(page, '助手设置').click()
  await page.getByRole('switch', { name: '长期记忆' }).press('Space')
  await page.getByRole('switch', { name: '长期记忆', checked: false }).waitFor({ state: 'attached' })
  assert.equal(await page.getByRole('dialog').getByText('逐项确认').count(), 0)
  assert.deepEqual(changes, [{ memoryEnabled: false }])
  await button(page, '清空全部记忆').click()
  await button(page, '取消').click()
  assert.equal(clears, 0)
  await button(page, '清空全部记忆').click()
  await button(page, '清空记忆').click()
  await page.getByText('已清空全部记忆').waitFor()
  assert.equal(clears, 1)
})

browserTest('草稿与发布回执按返回编号打开业务记录，详情采用业务页面的文案和时间格式', async page => {
  const draft = { id: 15, title: '取件草稿', draftVersion: 2, createdAt: '2027-01-01T08:00:00+08:00' }
  const task = { id: 144, title: '代取快递', status: 'OPEN', deliveryLocation: '北门', cancelledAt: null, termsVersion: 1 }
  await setup(page, detail({ timeline: [
    { kind: 'tool_call', itemId: 'call:a', toolCallId: 'a', name: 'create_task_draft', arguments: {} },
    { kind: 'tool_result', itemId: 'result:a', toolCallId: 'a', status: 'success', content: JSON.stringify(draft) },
    { kind: 'tool_call', itemId: 'call:b', toolCallId: 'b', name: 'publish_task_draft', arguments: { draftId: 15 } },
    { kind: 'tool_result', itemId: 'result:b', toolCallId: 'b', status: 'success', content: JSON.stringify(task) }
  ] }))
  await page.goto(url)
  const draftLink = page.getByRole('link', { name: '查看草稿', exact: true })
  const taskLink = page.getByRole('link', { name: '查看任务', exact: true })
  assert.equal(await draftLink.getAttribute('href'), '/workspace/drafts/15')
  assert.equal(await taskLink.getAttribute('href'), '/tasks/144')
  assert.equal(await taskLink.getAttribute('target'), '_blank')
  await page.getByText('保存任务草稿 · 已完成').click()
  await page.getByText(/2027年1月1日 08:00/).waitFor()
  await page.getByText('发布草稿 · 已完成').click()
  await page.getByText('交付地点', { exact: true }).waitFor()
  await page.getByText('招募中', { exact: true }).waitFor()
  assert.equal(await page.getByText('未填写', { exact: true }).count(), 0)
})

browserTest('新建对话入口只在悬停时高亮，历史列表独立滚动加载下一页', async page => {
  const state = detail({ timeline: [{ kind: 'message', role: 'user', itemId: 'first', content: '之前的问题' }] })
  const pages: number[] = []
  await setup(page, state)
  await page.route(api + '/threads?*', route => {
    const page = Number(new URL(route.request().url()).searchParams.get('page'))
    pages.push(page)
    const items = Array.from({ length: 20 }, (_, i) => ({
      ...state, threadId: 'thread-' + page + '-' + i, title: '对话 ' + ((page - 1) * 20 + i + 1)
    }))
    return result(route, { items, page, hasMore: page === 1 })
  })
  await page.goto(url)
  await page.getByText('之前的问题').waitFor()
  const create = page.getByRole('link', { name: '新建对话' })
  const background = () => create.evaluate(el => getComputedStyle(el).backgroundColor)
  const normal = await background()
  await create.hover()
  assert.notEqual(await background(), normal)
  await create.click()
  await page.getByRole('heading', { name: '今天想办点什么？' }).hover()
  assert.equal(await background(), normal)
  assert.equal(await page.locator('.history .selected').count(), 0)
  assert.equal(await page.locator('.conversation header').count(), 0)
  const position = await create.boundingBox()
  const form = await page.locator('.composer form').boundingBox()
  assert.equal(await page.locator('.empty button').count(), 3)
  const history = page.getByRole('navigation', { name: '历史会话' })
  await history.getByText('对话 20').waitFor()
  assert.deepEqual(pages, [1])
  await history.evaluate(el => { el.scrollTop = el.scrollHeight })
  await history.getByText('对话 21').waitFor()
  assert.deepEqual(pages, [1, 2])
  assert.deepEqual(await page.locator('.composer form').boundingBox(), form)
  assert.deepEqual(await create.boundingBox(), position)
})

browserTest('重命名同步更新列表和标题，确认删除当前对话后返回新对话', async page => {
  let archived = false
  let readsAfterArchive = 0
  const state = detail({ timeline: [{ kind: 'message', itemId: 'message:task', role: 'user', content: '帮我比较任务' }] })
  await page.route(api + '/threads?*', route => result(route, { items: archived ? [] : [state], page: 1, hasMore: false }))
  await page.route(thread + '?*', route => {
    if (archived) readsAfterArchive++
    return result(route, state)
  })
  await page.route(thread, route => {
    if (route.request().method() === 'PATCH') {
      state.title = route.request().postDataJSON().title
      return result(route, state)
    }
    archived = route.request().method() === 'DELETE'
    return result(route, null)
  })
  await page.goto(url)
  await message(page).fill('未发送的内容')
  const menu = button(page, '对话操作')
  await button(page, state.title!).click()
  await page.getByRole('menuitem', { name: '重命名' }).click()
  const input = page.getByRole('dialog').getByRole('textbox')
  await input.fill('   ')
  await button(page, '保存').click()
  await page.getByText('请输入对话标题').waitFor()
  await input.fill('  周末安排  ')
  await button(page, '保存').click()
  await page.getByRole('heading', { name: '周末安排' }).waitFor()
  await page.getByRole('link', { name: '周末安排' }).waitFor()
  await menu.click()
  await page.getByRole('menuitem', { name: '删除' }).click()
  await button(page, '取消').click()
  assert.equal(archived, false)
  await menu.click()
  await page.getByRole('menuitem', { name: '删除' }).click()
  await button(page, '删除').click()
  await page.waitForURL('**/workspace/agent')
  assert.equal(await page.getByText('对话已删除').count(), 0)
  assert.ok(archived)
  assert.equal(readsAfterArchive, 0)
  assert.equal(await message(page).textContent(), '')
  assert.equal(await page.getByText('帮我比较任务').count(), 0)
  assert.equal(await page.locator('.conversation header').count(), 0)
})

browserTest('窄屏新对话可从左上角进入历史，长标题不挤掉新建入口', async page => {
  const title = '比较下周仙林校区可以接的代取任务'.repeat(4)
  await setup(page, detail({ title }))
  await page.setViewportSize({ width: 375, height: 740 })
  await page.goto('/workspace/agent')
  await button(page, '历史会话').click()
  await page.getByRole('link', { name: title }).click()
  await page.getByRole('dialog').waitFor({ state: 'hidden' })
  const heading = button(page, title)
  await heading.waitFor()
  assert.ok(await heading.locator('span').evaluate(el => el.scrollWidth > el.clientWidth))
  const create = page.getByRole('link', { name: '新建对话' })
  const box = (await create.boundingBox())!
  assert.ok(box.x + box.width <= 375)
  await create.click()
  await page.getByRole('heading', { name: '今天想办点什么？' }).waitFor()
  assert.equal(await page.locator('.conversation header').count(), 0)
  await button(page, '历史会话').click()
  await page.getByRole('link', { name: title }).waitFor()
})

browserTest('助手流式回复和历史回看都排版行内与独立公式，窄屏长公式可单独滚动', async page => {
  const state = detail()
  const inline = '\\zeta(s)'
  const block = '\\operatorname{Re}(s)=\\tfrac12'
  const long = 'a_1+a_2+'.repeat(10) + 'a_n'
  const content = '函数 \\(' + inline + '\\) 和 $x^2$。\n\n\\[' + block + '\\]\n\n$$' + long + '$$\n\n示例 ' + '`$x^2$`'
  await setup(page, state)
  await page.route(stream, route => {
    const messageId = 'math'
    state.timeline = [{ kind: 'message', role: 'assistant', itemId: 'message:' + messageId, content }]
    return respond(route, [
      { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
      ...content.match(/[\s\S]{1,5}/g)!.map(delta => ({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta })),
      { type: 'TEXT_MESSAGE_END', messageId }
    ])
  })
  await page.goto(url)
  await message(page).fill('展示公式')
  await button(page, '发送').click()
  const answer = page.locator('article.assistant')
  for (const reload of [false, true]) {
    if (reload) await page.reload()
    await answer.locator('code').waitFor()
    await answer.locator('.katex-html').nth(3).waitFor()
    assert.deepEqual(await answer.locator('.katex annotation').allTextContents(), [inline, 'x^2', block, long])
    assert.equal(await answer.locator('.katex-display').count(), 2)
    assert.equal(await answer.locator('code').textContent(), '$x^2$')
  }
  await page.setViewportSize({ width: 375, height: 812 })
  await page.evaluate(() => document.fonts.ready)
  assert.ok(await answer.locator('.math-block').last().evaluate(el => el.scrollWidth > el.clientWidth && getComputedStyle(el).overflowX === 'auto'))
  assert.ok(await answer.evaluate(el => el.scrollWidth === el.clientWidth))
})
