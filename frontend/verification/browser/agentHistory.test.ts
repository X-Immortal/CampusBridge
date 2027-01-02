import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { Locator } from 'playwright'
import type { TimelineItem } from '@/api/agent'
import { taskDetail } from '../fixtures'
import { browserTest, button, result } from './fixture'
import { api, detail, message, respond, setup, stream, thread, url } from './agentFixture'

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

browserTest('在会话底部展开工作过程和工具详情时标题留在原位，收起后正文复位', async page => {
  const turnStartedAt = new Date().toISOString()
  await setup(page, detail({ timeline: [
    { turnStartedAt, kind: 'message', itemId: 'user', role: 'user', content: '任务说明\n'.repeat(40) },
    { turnStartedAt, kind: 'tool_call', itemId: 'call', toolCallId: 'save', name: 'create_task_draft', arguments: {} },
    { turnStartedAt, kind: 'tool_result', itemId: 'result', toolCallId: 'save', status: 'success', content: '{"title":"取件草稿"}' },
    { turnStartedAt, kind: 'message', role: 'assistant', itemId: 'done', durationMs: 10000, content: '已保存。' }
  ] }))
  await page.goto(url)
  const answer = page.locator('article.assistant')
  const answerTop = () => answer.evaluate(async el => {
    await new Promise(requestAnimationFrame)
    await Promise.all(el.getAnimations().map(animation => animation.finished))
    return el.getBoundingClientRect().top
  })
  async function checkExpansion(control: Locator) {
    const before = await answerTop()
    const top = (await control.boundingBox())!.y
    await control.click()
    assert.ok(await answerTop() > before)
    assert.equal((await control.boundingBox())!.y, top)
    await control.press('Enter')
    assert.equal(await answerTop(), before)
  }
  await answer.getByText('已保存。').waitFor()
  const timer = button(page, '已工作 10 秒')
  await checkExpansion(timer)
  await timer.click()
  await button(page, '回到最新').click()
  await checkExpansion(page.getByText('保存任务草稿 · 已完成'))
})

browserTest('翻看早期记录时保留阅读位置，助手正文按屏宽打开业务链接，转义原始 HTML', async page => {
  const content = '比较这两条任务。\n\n|地点|报酬|\n|---|---|\n|仙林|10|\n|鼓楼|5|\n\n[查看任务](/tasks/' + uuid(1) + ')\n\n<img src=x>\n\n```js\nconst n = 3'
  const rows = (first: number, count: number): TimelineItem[] => Array.from({ length: count }, (_, i) => ({
    kind: 'message', role: 'user', content: '这是第 ' + (first + i) + ' 条消息', itemId: 'message:' + (first + i)
  }))
  const state = detail({
    hasMore: true, nextBefore: 'message:11', timeline: [
      ...rows(11, 4), { kind: 'message', role: 'assistant', itemId: 'message:15', content }, ...rows(16, 14)
    ]
  })
  await setup(page, state)
  await page.context().route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, taskDetail()))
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
  await task.waitForURL(`**/tasks/${uuid(1)}`)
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
  await page.waitForURL(`**/tasks/${uuid(1)}`)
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
  await page.goto('/agent')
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
  await page.goto('/agent')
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

browserTest('新建对话入口只在悬停时高亮，历史列表独立滚动加载下一页', async page => {
  const state = detail({ timeline: [{ kind: 'message', role: 'user', itemId: 'first', content: '之前的问题' }] })
  const pages: number[] = []
  await setup(page, state)
  await page.route(api + '/threads?*', route => {
    const page = Number(new URL(route.request().url()).searchParams.get('page'))
    pages.push(page)
    const items = Array.from({ length: 20 }, (_, i) => ({
      ...state, threadId: uuid(page * 20 + i), title: '对话 ' + ((page - 1) * 20 + i + 1)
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
  await page.waitForURL('**/agent')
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
  await page.goto('/agent')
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
