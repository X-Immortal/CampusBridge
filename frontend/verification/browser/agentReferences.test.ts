import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { AgentSchema } from '@/api/agent'
import { referenceParts } from '@/composables/references'
import { taskDetail } from '../fixtures'
import { browserTest, button, result } from './fixture'
import { api, detail, message, respond, setup, stream, thread, url } from './agentFixture'

browserTest('从任务详情引用所见版本，追加帖子并移除多余引用，窄屏返回保留输入和顺序', async page => {
  const state = detail()
  await setup(page, state)
  await page.route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, taskDetail({ termsVersion: 3 })))
  await page.route('**/api/v1/content?*', route => {
    const itemType = new URL(route.request().url()).searchParams.get('itemTypes')
    const item = itemType === 'TASK' ? { sourceId: uuid(2), title: '另一份任务' } : { sourceId: uuid(8), title: '求助帖' }
    return result(route, { items: [{ ...item, itemType }], total: 1, size: 8, page: 1 })
  })
  await page.route(api + '/threads', route => result(route, state))
  let sent: AgentSchema<'StreamInput'> | undefined
  await page.route(stream, route => {
    sent = route.request().postDataJSON()
    return respond(route)
  })
  await page.goto(`/tasks/${uuid(1)}`)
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
  assert.equal(sent?.messages[0].content, `[帮忙取件](cb://task/${uuid(1)}?version=3)这两条有关联吗？[求助帖](cb://post/${uuid(8)})`)
  assert.equal(sent?.messages.length, 1)
})

browserTest('加号面板与输入框等宽，按类型选择后按顺序发给助手', async page => {
  await setup(page, detail())
  async function list(path: string, ...items: object[]) {
    await page.route('**/api/v1/' + path + '?*', route => result(route, { items, total: items.length, page: 1, size: 8 }))
  }
  await list('users/search', { userId: uuid(4), nickname: '小林' })
  await list('notifications', { id: uuid(7), title: '取件提醒' })
  await list('task-drafts/page', { id: uuid(9), title: '代取快递草稿', draftVersion: 5 })
  await list('content', { itemType: 'POST', sourceId: uuid(8), title: '自习室推荐' })
  await list(`posts/${uuid(8)}/replies`, { id: uuid(21), content: '图书馆', childCount: 1 })
  await list(`posts/${uuid(8)}/replies/${uuid(21)}/children`, { id: uuid(22), content: '四楼还有座位' })
  await list('users/me/tasks', { id: uuid(3), title: '帮忙搬书', termsVersion: 4, candidateCount: 2 })
  await list('task-applications/mine/page', { task: { title: '拼车' }, application: { taskId: uuid(6), id: uuid(20) } })
  await page.route(`**/api/v1/tasks/${uuid(3)}/applications`, route => result(route, [
    { applicationId: uuid(11), nickname: '小王' }, { applicationId: uuid(12), nickname: '小赵' }
  ]))
  await page.route(`**/api/v1/tasks/${uuid(3)}`, route => result(route, {
    submissions: [{ proof: { id: uuid(13), description: '已送到宿舍' } }],
    negotiations: [{ id: uuid(14), reason: '时间冲突' }]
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
    { type: 'task', taskId: uuid(3), termsVersion: 4 }, { type: 'user', userId: uuid(4) }, { type: 'notification', notificationId: uuid(7) },
    { type: 'draft', draftId: uuid(9), draftVersion: 5 }, { type: 'reply', postId: uuid(8), replyId: uuid(21) },
    { type: 'reply', postId: uuid(8), replyId: uuid(22) }, { type: 'application', taskId: uuid(3), applicationId: uuid(12) },
    { type: 'application', taskId: uuid(6), applicationId: uuid(20) }, { type: 'proof', taskId: uuid(3), proofId: uuid(13) },
    { type: 'negotiation', taskId: uuid(3), negotiationId: uuid(14) }
  ])
})

browserTest('重新打开聊天时显示保存的名称，缺少名称的记录仅显示类型，链接仍指向原记录', async page => {
  await setup(page, detail({ timeline: [{
    kind: 'message', role: 'user', itemId: 'message:old', content: `看看[代取包裹](cb://task/${uuid(101)}?version=3)和[](cb://post/${uuid(28)})`
  }] }))
  await page.goto(url)
  const row = page.locator('article.user')
  assert.equal(await row.getByRole('link', { name: '代取包裹' }).getAttribute('href'), `/tasks/${uuid(101)}`)
  assert.equal(await row.getByRole('link', { name: '帖子' }).getAttribute('href'), `/posts/${uuid(28)}`)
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
  await page.route(`**/api/v1/task-drafts/${uuid(5)}`, route => result(route, { ...taskDetail(), id: uuid(5), draftVersion: 6 }))
  await page.goto(`/drafts/${uuid(5)}`)
  const title = page.getByLabel('任务标题')
  await title.fill('刚改过的标题')
  const [assistant] = await Promise.all([page.context().waitForEvent('page'), button(page, '问助手').click()])
  await assistant.getByRole('link', { name: /任务草稿/ }).waitFor()
  assert.equal(await message(assistant).textContent(), '任务草稿')
  assert.ok(!assistant.url().includes('刚改过的标题'))
  assert.equal(await title.inputValue(), '刚改过的标题')
})

browserTest('句中 @ 搜索支持键盘插入、退格和撤销，重复引用按正文顺序发送', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: uuid(2), nickname: '小林' }, { userId: uuid(3), nickname: '林[一]' }], total: 2, page: 1, size: 2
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
  const link = `[林\\[一\\]](cb://user/${uuid(3)})`
  assert.equal(sent.postDataJSON().messages[0].content, '请问' + link + '能帮忙吗？' + link)
  await page.locator('article.user a').last().waitFor()
  assert.equal(await page.locator('article.user a').count(), 2)
  await input.press('Control+z')
  assert.equal(await input.textContent(), '')
})

browserTest('运行中可以单独发送行内引用，退出搜索后保留输入', async page => {
  await setup(page, detail({ executionState: 'running', isInitiator: true }))
  await page.route('**/api/v1/task-drafts/page?*', route => result(route, {
    items: [{ id: uuid(9), title: '取件', draftVersion: 5 }], total: 1, page: 1, size: 2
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
  assert.equal(sent.postDataJSON().messages[0].content, `[取件](cb://draft/${uuid(9)}?version=5)`)
  await button(page, '停止').waitFor()
})

browserTest('加号多选插入原光标位置，一次撤销整批选择，粘贴保留换行和引用', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: uuid(2), nickname: '小林' }, { userId: uuid(3), nickname: '小赵' }], total: 2, page: 1, size: 2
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
  await input.evaluate((el, taskId) => {
    const data = new DataTransfer()
    data.setData('text/plain', `看[代取快递](cb://task/${taskId}?version=2)\n明天再`)
    el.dispatchEvent(new ClipboardEvent('paste', { clipboardData: data, bubbles: true, cancelable: true }))
  }, uuid(9))
  await input.getByRole('link', { name: '代取快递' }).waitFor()
  const beforeConfirm = await input.innerText()
  await input.dispatchEvent('keydown', { key: 'Enter', isComposing: true })
  assert.equal(await input.innerText(), beforeConfirm)
  const [sent] = await Promise.all([page.waitForRequest(stream), input.press('Enter')])
  assert.equal(sent.postDataJSON().messages[0].content, `请看[代取快递](cb://task/${uuid(9)}?version=2)\n明天再来`)
})

browserTest('@ 与加号共用添加面板，从分类多选后只替换光标处的 @', async page => {
  await setup(page, detail())
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: uuid(2), nickname: '小林' }, { userId: uuid(3), nickname: '小赵' }], total: 2, page: 1, size: 2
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
    const item = itemType === 'TASK' ? { sourceId: uuid(2), title: '取件任务' } : { sourceId: uuid(8), title: '任务发布指南' }
    return result(route, { items: [{ ...item, itemType }], total: 1, size: 2, page: 1 })
  })
  await page.route('**/api/v1/task-drafts/page?*', route => result(route, {
    items: [{ id: uuid(9), title: '搬书任务', draftVersion: 2 }], total: 1, page: 1, size: 2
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
    items: [{ userId: uuid(4), nickname: '小林' }], total: 1, page: 1, size: 2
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
  assert.equal(sent.postDataJSON().messages[0].content, `原来的要求\n后来@[小林](cb://user/${uuid(4)})`)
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
    items: [{ userId: uuid(4), nickname: '小林' }], total: 1, page: 1, size: 2
  }))
  await input.fill('@小')
  await menu.getByText('部分内容搜索失败').waitFor()
  await menu.getByText('小林').click()
  assert.equal(await input.textContent(), '小林')
})
