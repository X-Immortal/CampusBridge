import assert from 'node:assert/strict'
import type { Page } from 'playwright'
import { browserTest, button, image, post, result, token } from './fixture'
import { detail, message, respond, setup, stream, url } from './agentFixture'

async function streamAnswer(page: Page, prompt: string, content: string) {
  const state = detail()
  await setup(page, state)
  await page.route(stream, route => {
    const messageId = 'reply'
    state.timeline = [{ kind: 'message', role: 'assistant', itemId: 'message:' + messageId, content }]
    return respond(route, [
      { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' },
      ...content.match(/[\s\S]{1,5}/g)!.map(delta => ({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta })),
      { type: 'TEXT_MESSAGE_END', messageId }
    ])
  })
  await page.goto(url)
  await message(page).fill(prompt)
  await button(page, '发送').click()
  return page.locator('article.assistant')
}

browserTest('助手正文按对象类型展示业务引用，流式消息和历史使用相同的详情入口', async page => {
  const links = [
    ['搬书', 'task/3', '/tasks/3'], ['取件草稿', 'draft/9', '/workspace/drafts/9'],
    ['猫咪帖子', 'post/134', '/posts/134'], ['小林', 'user/4', '/users/4'],
    ['图书馆门口', 'reply/134/21', '/posts/134?reply=21'], ['小赵的申请', 'application/3/12', '/tasks/3?application=12'],
    ['送达照片', 'proof/3/13', '/tasks/3?proof=13'], ['时间冲突', 'negotiation/3/14', '/tasks/3?negotiation=14']
  ]
  const content = '可以看看' + links.map(([name, path]) => '[' + name + '](cb://' + path + ')').join('、')
    + '，还有[取件提醒](cb://notification/7)。\n\n[缺少帖子](cb://reply/21) [无效](cb://task/0) [未知](cb://other/1)'
    + ' [超出范围](cb://user/9007199254740993) [多余参数](cb://post/2/3) [官网](https://example.org/)'
  await page.route('**/api/v1/notifications/7', route => result(route, { title: '取件提醒', content: '明早九点取件' }))
  const answer = await streamAnswer(page, '查看记录', content)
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

browserTest('业务图片在助手正文中可内嵌或点击查看，流式和历史均按当前权限取图', async page => {
  const content = '![校园猫咪](cb://post/73/image/7)\n\n[查看猫咪原图](cb://post/73/image/7)\n\n'
    + '![越界](cb://post/73/image/9007199254740993) ![无效](cb://post/73/image/0) [多余路径](cb://user/9/avatar/a)'
  const requested: string[] = []
  await page.route('**/api/v1/posts/73/images/*', route => {
    requested.push(route.request().url().split('/').pop()! + ' ' + route.request().headers().authorization)
    return requested.length <= 2 ? route.fulfill({ contentType: 'image/png', body: image })
      : route.fulfill({ status: 403, json: { code: 'FORBIDDEN', message: '无权访问' } })
  })
  const answer = await streamAnswer(page, '给我看一下这张图', content)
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

browserTest('助手流式回复和历史回看都排版行内与独立公式，窄屏长公式可单独滚动', async page => {
  const inline = '\\zeta(s)'
  const block = '\\operatorname{Re}(s)=\\tfrac12'
  const long = 'a_1+a_2+'.repeat(10) + 'a_n'
  const content = '函数 \\(' + inline + '\\) 和 $x^2$。\n\n\\[' + block + '\\]\n\n$$' + long + '$$\n\n示例 ' + '`$x^2$`'
  const answer = await streamAnswer(page, '展示公式', content)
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

browserTest('实时查询与历史回看都只显示搜索摘要、帖子链接和一条图片回执', async page => {
  const calls = [
    { name: 'search_community_posts', args: { keyword: '自习' }, data: { items: [post], page: 1, size: 20, total: 181 } },
    { name: 'get_post_detail', args: { postId: post.id }, data: { post: { ...post, uri: 'cb://post/' + post.id }, likedByCurrentUser: false, markedByCurrentUser: true } },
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

browserTest('草稿与发布回执按资源 URI 打开业务记录，详情采用业务页面的文案和时间格式', async page => {
  const draft = { id: 15, uri: 'cb://draft/15', title: '取件草稿', draftVersion: 2, createdAt: '2027-01-01T08:00:00+08:00' }
  const task = { id: 144, uri: 'cb://task/144', title: '代取快递', status: 'OPEN', deliveryLocation: '北门', cancelledAt: null, termsVersion: 1 }
  const turnStartedAt = new Date().toISOString()
  await setup(page, detail({ timeline: [
    { kind: 'message', itemId: 'message:previous', role: 'user', content: '上一轮消息\n'.repeat(40) },
    { turnStartedAt, kind: 'tool_call', itemId: 'call:a', toolCallId: 'a', name: 'create_task_draft', arguments: {} },
    { turnStartedAt, kind: 'tool_result', itemId: 'result:a', toolCallId: 'a', status: 'success', content: JSON.stringify(draft) },
    { turnStartedAt, kind: 'tool_call', itemId: 'call:b', toolCallId: 'b', name: 'publish_task_draft', arguments: { draftId: 15 } },
    { turnStartedAt, kind: 'tool_result', itemId: 'result:b', toolCallId: 'b', status: 'success', content: JSON.stringify(task) },
    { turnStartedAt, kind: 'message', role: 'assistant', itemId: 'message:done', durationMs: 10000, content: '[我的草稿](cb://draft/15)' }
  ] }))
  await page.goto(url)
  await page.getByRole('link', { name: '我的草稿' }).waitFor()
  assert.equal(await page.locator('.tool-step').count(), 0)
  const timer = button(page, '已工作 10 秒')
  const positions = () => page.locator('.transcript').evaluate(async list => {
    await new Promise(requestAnimationFrame)
    await Promise.all(list.getAnimations({ subtree: true }).map(animation => animation.finished))
    return ['.timer', '.assistant'].map(selector => list.querySelector(selector)!.getBoundingClientRect().top)
  })
  assert.ok(await page.locator('.timeline .scroll').evaluate(el => el.scrollTop > 0 && el.scrollHeight - el.clientHeight - el.scrollTop < 1))
  const [start, answer] = await positions()
  await timer.click()
  const [expanded, pushed] = await positions()
  assert.equal(expanded, start)
  assert.ok(pushed > answer)
  await timer.click()
  assert.deepEqual(await positions(), [start, answer])
  await timer.click()
  const draftLink = page.getByRole('link', { name: '查看草稿', exact: true })
  const taskLink = page.getByRole('link', { name: '查看任务', exact: true })
  assert.equal(await draftLink.getAttribute('href'), '/workspace/drafts/15')
  assert.equal(await taskLink.getAttribute('href'), '/tasks/144')
  assert.equal(await taskLink.getAttribute('target'), '_blank')
  await button(page, '回到最新').click()
  const draftSummary = page.getByText('保存任务草稿 · 已完成')
  const [toolStart, collapsedAnswer] = await positions()
  await draftSummary.click()
  await page.getByText(/2027年1月1日 08:00/).waitFor()
  const [toolExpanded, expandedAnswer] = await positions()
  assert.equal(toolExpanded, toolStart)
  assert.ok(expandedAnswer > collapsedAnswer)
  await draftSummary.press('Enter')
  assert.deepEqual(await positions(), [toolStart, collapsedAnswer])
  await page.getByText('发布草稿 · 已完成').click()
  await page.getByText('交付地点', { exact: true }).waitFor()
  await page.getByText('招募中', { exact: true }).waitFor()
  assert.equal(await page.getByText('未填写', { exact: true }).count(), 0)
})
