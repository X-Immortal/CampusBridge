import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import { browserTest, image, mockOpenDispute, post, result } from './fixture'

browserTest('直接进入消息页只查一次两类未读数，仅有通知时打开通知列表', async page => {
  const requests: string[] = []
  await page.route('**/api/v1/*/unread-count', route => {
    const channel = new URL(route.request().url()).pathname.split('/').at(-2)!
    requests.push(channel)
    return result(route, { unreadCount: channel === 'notifications' ? 1 : 0 })
  })
  await page.goto('/workspace/messages')
  await page.waitForURL('**/workspace/messages/notifications')
  assert.deepEqual(requests.sort(), ['conversations', 'notifications'])
})

browserTest('在主页拉黑、从黑名单解除时同步其他标签页的私信和主页', async page => {
  const context = page.context()
  let blocked = false
  await context.route(`**/api/v1/users/${uuid(4)}/profile`, route => result(route, { userId: uuid(4), nickname: '小林' }))
  await context.route(`**/api/v1/conversations/${uuid(3)}/read`, route => result(route, { id: uuid(3), peerUserId: uuid(4), peerNickname: '小林' }))
  await context.route(`**/api/v1/blocks/check/${uuid(4)}`, route => result(route, { blocked }))
  await context.route('**/api/v1/blocks', route => result(route, blocked ? [{ blockedId: uuid(4), blockedNickname: '小林' }] : []))
  await context.route(`**/api/v1/blocks/${uuid(4)}`, route => {
    blocked = route.request().method() === 'POST'
    return result(route, { blocked })
  })
  await page.goto(`/workspace/messages/${uuid(3)}`)
  const editor = page.getByRole('textbox', { name: '私信消息' })
  await editor.waitFor()
  const list = await context.newPage()
  await list.goto('/workspace/profile?section=blocks')
  const empty = list.getByText('当前没有拉黑的用户')
  await empty.waitFor()
  const profile = await context.newPage()
  await profile.goto(`/users/${uuid(4)}`)
  await profile.getByRole('button', { name: '更多操作' }).click()
  await profile.getByText('拉黑该用户', { exact: true }).click()
  await profile.getByRole('button', { name: '确认拉黑' }).click()
  await profile.getByRole('button', { name: '解除拉黑' }).waitFor()
  await page.getByText('已拉黑', { exact: true }).waitFor()
  assert.equal(await editor.count(), 0)
  await list.bringToFront()
  await list.getByRole('button', { name: '解除拉黑 小林' }).click()
  await list.getByRole('button', { name: '确认解除' }).click()
  await empty.waitFor()
  await editor.waitFor()
  await profile.getByRole('button', { name: '关注', exact: true }).waitFor()
})

browserTest('私信拉黑后收起输入框，解除后恢复输入', async page => {
  await page.route(`**/api/v1/conversations/${uuid(3)}/read`, route => result(route, { id: uuid(3), peerUserId: uuid(4), peerNickname: '小林' }))
  await page.route(`**/api/v1/blocks/check/${uuid(4)}`, route => result(route, { blocked: false }))
  await page.route(`**/api/v1/blocks/${uuid(4)}`, route => result(route, { blocked: route.request().method() === 'POST' }))
  await page.goto(`/workspace/messages/${uuid(3)}`)
  const editor = page.getByRole('textbox', { name: '私信消息' })
  const menu = page.getByRole('button', { name: '更多会话操作' })
  await editor.waitFor()
  await menu.click()
  await page.getByText('拉黑对方', { exact: true }).click()
  await page.getByRole('button', { name: '确认拉黑' }).click()
  await page.getByText('已拉黑', { exact: true }).waitFor()
  assert.equal(await editor.count(), 0)
  await menu.click()
  await page.getByText('解除拉黑', { exact: true }).click()
  await editor.waitFor()
})

browserTest('私信搜索按回车只查一次，更换关键词后立即移除旧候选人', async page => {
  const queries: string[] = []
  await page.route('**/api/v1/users/search?*', route => {
    const keyword = new URL(route.request().url()).searchParams.get('keyword')!
    queries.push(keyword)
    return result(route, { items: [{ userId: uuid(4), nickname: keyword + '同学' }], total: 1 })
  })
  await page.goto('/workspace/messages?tab=private')
  const field = page.getByPlaceholder('搜索同学昵称')
  await field.waitFor()
  await page.clock.install()
  await field.fill('小林')
  await field.press('Enter')
  await page.getByText('小林同学').waitFor()
  await page.clock.fastForward(500)
  await field.fill('小刘')
  assert.equal(await page.getByText('小林同学').count(), 0)
  await page.clock.fastForward(500)
  await page.getByText('小刘同学').waitFor()
  assert.deepEqual(queries, ['小林', '小刘'])
})

browserTest('切换私信和通知时分别保留栏宽，通知页按分类检索', async page => {
  await page.route('**/api/v1/notifications?*', route => {
    const query = new URL(route.request().url()).searchParams
    const match = query.get('category') === 'TASK' && query.get('keyword') === '取书'
    const items = match ? [{ id: uuid(1), title: '取书任务已完成', relatedType: 'TASK', relatedId: uuid(7) }] : []
    return result(route, { items, total: items.length })
  })
  await page.goto('/workspace/messages?tab=private')
  const handle = page.getByRole('separator', { name: '调整会话列表宽度' })
  await handle.hover()
  const start = Number(await handle.getAttribute('aria-valuenow'))
  const box = (await handle.boundingBox())!
  await page.mouse.down()
  await page.mouse.move(box.x + box.width / 2 + 30, box.y + box.height / 2)
  await page.mouse.up()
  const resized = await handle.getAttribute('aria-valuenow')
  assert.ok(Number(resized) > start)
  const navigation = page.getByLabel('消息分类')
  await navigation.getByText('通知', { exact: true }).click()
  const noticeHandle = page.getByRole('separator', { name: '调整通知分类宽度' })
  const noticeWidth = Number(await noticeHandle.getAttribute('aria-valuenow'))
  await noticeHandle.press('ArrowRight')
  assert.equal(Number(await noticeHandle.getAttribute('aria-valuenow')), noticeWidth + 10)
  await page.getByRole('button', { name: '任务进展' }).click()
  await page.getByRole('heading', { name: '任务进展' }).waitFor()
  const search = page.getByPlaceholder('搜索通知')
  await search.fill('取书')
  await search.press('Enter')
  await page.getByText('取书任务已完成', { exact: true }).waitFor()
  await navigation.getByText('私信', { exact: true }).click()
  assert.equal(await handle.getAttribute('aria-valuenow'), resized)
  await navigation.getByText('通知', { exact: true }).click()
  assert.equal(Number(await noticeHandle.getAttribute('aria-valuenow')), noticeWidth + 10)
})

browserTest('保存草稿使用当前版本，冲突后保留输入并可另存为新草稿', async page => {
  const saved = { id: uuid(4), draftVersion: 3, title: '帮我打印' }
  let version: string | null = null
  await page.route(`**/api/v1/task-drafts/${uuid(4)}`, route => result(route, saved))
  await page.route(`**/api/v1/task-drafts/${uuid(4)}?*`, route => {
    version = new URL(route.request().url()).searchParams.get('draftVersion')
    return route.fulfill({ status: 409, json: { code: 'RESOURCE_CONFLICT', message: '草稿已更新' } })
  })
  let copy: typeof saved
  await page.route('**/api/v1/task-drafts', route => {
    copy = { ...route.request().postDataJSON(), id: uuid(5), draftVersion: 1 }
    return result(route, copy)
  })
  await page.route(`**/api/v1/task-drafts/${uuid(5)}`, route => result(route, copy))
  await page.goto(`/workspace/drafts/${uuid(4)}`)
  const title = page.getByPlaceholder('任务标题')
  await title.fill('帮我打印三份讲义')
  await page.getByRole('button', { name: '保存草稿' }).click()
  const saveCopy = page.getByRole('button', { name: '另存为新草稿' })
  await saveCopy.waitFor()
  assert.equal(version, '3')
  assert.equal(await title.inputValue(), '帮我打印三份讲义')
  await saveCopy.click()
  await page.waitForURL(`**/workspace/drafts/${uuid(5)}`)
  assert.equal(await title.inputValue(), '帮我打印三份讲义')
})

browserTest('新任务离开时可继续编辑，再选择保存并离开只保存一次', async page => {
  const titles: string[] = []
  await page.route('**/api/v1/task-drafts', route => {
    const body = route.request().postDataJSON()
    titles.push(body.title)
    return result(route, { ...body, id: uuid(9), draftVersion: 1 })
  })
  await page.goto('/tasks/new')
  const title = page.getByPlaceholder('任务标题')
  await title.fill('代取快递')
  const home = page.getByRole('link', { name: '发现', exact: true }).first()
  await home.click()
  await page.getByRole('button', { name: '继续编辑' }).click()
  assert.equal(await title.inputValue(), '代取快递')
  await home.click()
  await page.getByRole('button', { name: '保存并离开' }).click()
  await page.waitForURL(url => url.pathname === '/')
  assert.deepEqual(titles, ['代取快递'])
})

browserTest('从帖子和同学搜索进入同一会话，只有帖子入口带上引用', async page => {
  const conversation = { id: uuid(3), peerUserId: uuid(4), peerNickname: '小林' }
  const requests: unknown[] = []
  await page.route('**/api/v1/conversations', route => {
    requests.push(route.request().postDataJSON())
    return result(route, conversation)
  })
  await page.route(`**/api/v1/conversations/${uuid(3)}/read`, route => result(route, conversation))
  await page.route(`**/api/v1/blocks/check/${uuid(4)}`, route => result(route, { blocked: false }))
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post: { ...post, authorId: uuid(4), authorName: '小林' } }))
  await page.route('**/api/v1/users/search?*', route => result(route, { items: [{ userId: uuid(4), nickname: '小林同学' }], total: 1 }))
  await page.goto(`/posts/${uuid(1)}`)
  await page.getByRole('button', { name: '私信', exact: true }).click()
  const quote = page.getByRole('button', { name: '取消引用' })
  await quote.waitFor()
  assert.deepEqual(Object.fromEntries(new URL(page.url()).searchParams), { contextType: 'POST', contextId: uuid(1) })
  const search = page.getByPlaceholder('搜索同学昵称')
  await search.fill('小林')
  await search.press('Enter')
  await page.getByRole('button', { name: /小林同学/ }).click()
  await page.waitForURL(`/workspace/messages/${uuid(3)}`)
  assert.equal(await search.inputValue(), '')
  assert.equal(await quote.count(), 0)
  assert.deepEqual(requests, [{ peerUserId: uuid(4) }, { peerUserId: uuid(4) }])
})

for (const [title, endpoint] of [['申请取消任务', 'negotiations'], ['申请平台介入', 'disputes']]) {
  browserTest(`${title}只提交当前弹窗中的原因`, async page => {
    await page.route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, {
      id: uuid(1), title: '帮忙搬桌子', requesterId: uuid(2), myRole: 'REQUESTER', providerId: uuid(4), providerName: '小林',
      rewardType: 'ONLINE', rewardAmount: 10, escrowStatus: 'FROZEN', status: 'IN_PROGRESS',
      deliveryDeadline: '2099-03-05T12:00:00', cancellationAt: '2099-03-06T12:00:00'
    }))
    const requests: unknown[] = []
    await page.route(`**/api/v1/tasks/${uuid(1)}/{negotiations,disputes}`, route => {
      const request = route.request()
      requests.push([new URL(request.url()).pathname, request.postDataJSON()])
      return result(route, { id: uuid(3) })
    })
    await page.goto(`/tasks/${uuid(1)}`)
    await page.getByRole('button', { name: '更多任务操作' }).click()
    await page.getByRole('menuitem', { name: title }).click()
    const dialog = page.getByRole('dialog', { name: title })
    const submit = dialog.getByRole('button', { name: '提交申请' })
    await submit.click()
    await dialog.getByText(/请填写(取消原因|问题描述)/).waitFor()
    assert.deepEqual(requests, [])
    await dialog.getByRole('textbox').fill('  活动时间有变  ')
    await submit.click()
    await dialog.waitFor({ state: 'hidden' })
    assert.deepEqual(requests, [[`/api/v1/tasks/${uuid(1)}/${endpoint}`, { reason: '活动时间有变' }]])
  })
}

browserTest('平台介入后可仅上传图片补充材料', async page => {
  await mockOpenDispute(page)
  const endpoint = `**/api/v1/disputes/${uuid(3)}/evidence/images`
  await page.route(endpoint, route => result(route, null))
  await page.goto(`/disputes/${uuid(3)}`)
  await page.getByRole('button', { name: '补充材料' }).click()
  const dialog = page.getByRole('dialog', { name: '补充材料' })
  const submit = dialog.getByRole('button', { name: '提交材料' })
  await submit.click()
  await dialog.getByText('请填写说明或添加图片').waitFor()
  await dialog.locator('input[type=file]').setInputFiles({ name: 'evidence.png', mimeType: 'image/png', buffer: image })
  await dialog.getByRole('button', { name: '预览 evidence.png', exact: true }).waitFor()
  const [request] = await Promise.all([page.waitForRequest(endpoint), submit.click()])
  await dialog.waitFor({ state: 'hidden' })
  const body = request.postDataBuffer()
  assert.ok(body)
  const data = await new Response(new Uint8Array(body), { headers: request.headers() }).formData()
  const file = data.get('files')
  assert.ok(file instanceof File)
  assert.equal(file.name, 'evidence.png')
  assert.deepEqual(Buffer.from(await file.arrayBuffer()), image)
  assert.equal(data.has('note'), false)
})
