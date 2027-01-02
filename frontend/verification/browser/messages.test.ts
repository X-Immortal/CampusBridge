import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { Page, WebSocketRoute } from 'playwright'
import { browserTest, button, formData, image, imageTransfer, pasteImage, result } from './fixture'

async function messageData(form: FormData) {
  const data = form.get('data')
  assert.ok(data instanceof File)
  return JSON.parse(await data.text())
}

const photoPath = `/api/v1/conversations/${uuid(3)}/messages/${uuid(2)}/images/`

function photo(index: number) {
  const fileId = uuid(index)
  return { type: 'image', fileId, imageUrl: photoPath + fileId }
}

async function waitForPhotos(page: Page, count: number) {
  await page.waitForFunction(expected => {
    const photos = document.querySelectorAll<HTMLImageElement>('img[alt^="私信图片"]')
    return photos.length === expected && Array.from(photos).every(photo => photo.naturalWidth > 0)
  }, count)
}

async function openThread(page: Page) {
  await page.route(`**/api/v1/conversations/${uuid(3)}/read`, route => result(route, { id: uuid(3), peerUserId: uuid(4), peerNickname: '小林' }))
  await page.route(`**/api/v1/blocks/check/${uuid(4)}`, route => result(route, { blocked: false }))
  await page.goto(`/messages/${uuid(3)}`)
  const editor = page.getByLabel('私信消息')
  await editor.waitFor()
  return editor
}

browserTest('私信换行时展开，删回短句或加宽到能放下一行时收起', async page => {
  await page.setViewportSize({ width: 390, height: 844 })
  const editor = await openThread(page)
  const expanded = page.locator('form.expanded').filter({ has: editor })
  await editor.fill('放一楼就好')
  await editor.press('Shift+Enter')
  await expanded.waitFor()
  await editor.press('Backspace')
  await expanded.waitFor({ state: 'hidden' })
  assert.equal(await editor.innerText(), '放一楼就好')

  const message = '纸箱和文件袋放在一起，方便的话拍张照片发我，谢谢！'
  await editor.fill(message)
  await expanded.waitFor()
  await page.setViewportSize({ width: 1280, height: 820 })
  await expanded.waitFor({ state: 'hidden' })
  assert.equal(await editor.innerText(), message)
})

browserTest('触屏私信按回车换行，发送时保留段落和空行', async page => {
  const editor = await openThread(page)
  const content = [{ type: 'text', text: '已送达\n\n请查收' }]
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, route =>
    result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), content }))
  const request = page.waitForRequest(`**/api/v1/conversations/${uuid(3)}/messages`)
  await editor.fill('已送达')
  await editor.press('Enter')
  await editor.press('Enter')
  await page.keyboard.insertText('请查收')
  await button(page, '发送').click()
  assert.deepEqual((await request).postDataJSON(), { content })
}, { hasTouch: true, viewport: { width: 390, height: 844 } })

browserTest('私信 @ 插入多种引用，只发送有序标识并按查看权限展示标题', async page => {
  const writes: unknown[] = []
  await page.route('**/api/v1/users/search?*', route => result(route, {
    items: [{ userId: uuid(5), nickname: '小林同学' }], total: 1, page: 1, size: 2
  }))
  await page.route('**/api/v1/content?*', route => {
    const params = new URL(route.request().url()).searchParams
    const items = params.get('keyword') === '取件' && params.get('itemTypes') === 'TASK'
      ? [{ itemType: 'TASK', sourceId: uuid(9), title: '图书馆取件' }] : []
    return result(route, { items, total: items.length, page: 1, size: 2 })
  })
  await page.route('**/api/v1/content/titles?*', route => result(route, [{ type: 'USER', id: uuid(5), title: '林同学' }]))
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, route => {
    const body = route.request().postDataJSON()
    writes.push(body)
    return result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), ...body })
  })
  const editor = await openThread(page)
  await button(page, '添加引用').click()
  const menu = page.getByRole('menu', { name: '添加内容' })
  assert.equal(await menu.getByRole('menuitem').count(), 4)
  await editor.fill('问问@林')
  await menu.getByText('小林同学').waitFor()
  await editor.press('Enter')
  await page.keyboard.insertText('能不能帮忙@取件')
  await menu.getByText('图书馆取件').click()
  await page.keyboard.insertText('？')
  await editor.press('Control+a')
  await editor.press('Control+x')
  await editor.press('Control+v')
  assert.equal(await editor.getByRole('link').count(), 2)
  await editor.press('Enter')
  await page.getByText('该任务暂不可见').waitFor()
  await page.getByRole('link', { name: '林同学', exact: true }).waitFor()
  assert.deepEqual(writes, [{ content: [
    { type: 'text', text: '问问' }, { type: 'user', userId: uuid(5) },
    { type: 'text', text: '能不能帮忙' }, { type: 'task', taskId: uuid(9) }, { type: 'text', text: '？' }
  ] }])
  assert.equal(await editor.textContent(), '')
})

browserTest('私信上传期间续写下一条，成功后只保留新草稿', async page => {
  const editor = await openThread(page)
  let finish!: () => void
  const pending = new Promise<void>(resolve => { finish = resolve })
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, async route => {
    await pending
    await result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), content: [{ type: 'text', text: '已送达' }] })
  })
  await editor.fill('已送达')
  await page.locator('input[type=file]').setInputFiles({ name: 'photo.png', mimeType: 'image/png', buffer: image })
  await editor.press('Enter')
  await editor.pressSequentially('下一条')
  finish()
  await page.locator('.msg-bubble').getByText('已送达').waitFor()
  assert.equal(await editor.textContent(), '下一条')
  assert.equal(await editor.getByAltText('待发送图片').count(), 0)
})

browserTest('私信发送中的图片占用额度，失败后恢复原图和续写内容', async page => {
  const editor = await openThread(page)
  let fail!: () => void
  const pending = new Promise<void>(resolve => { fail = resolve })
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, async route => {
    await pending
    await route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '图文发送失败' } })
  })
  const picker = page.locator('input[type=file]')
  const files = Array.from({ length: 9 }, (_, i) => ({ name: i + '.png', mimeType: 'image/png', buffer: image }))
  await editor.fill('第一条')
  await picker.setInputFiles(files)
  await editor.press('Control+a')
  await editor.press('Control+c')
  await editor.press('End')
  await editor.press('Enter')
  assert.ok(await button(page, '选择图片').isDisabled())
  await editor.pressSequentially('下一条')
  await editor.press('Control+v')
  await page.getByText('还有图片正在发送，请稍后再添加').waitFor()
  assert.equal(await editor.getByAltText('待发送图片').count(), 0)
  fail()
  await page.getByText('图文发送失败').waitFor()
  assert.equal(await editor.textContent(), '第一条下一条')
  assert.equal(await editor.getByAltText('待发送图片').count(), 9)
  assert.ok(await button(page, '发送').isEnabled())
})

browserTest('图文私信单次提交，发送失败后保留正文和全部图片供重试', async page => {
  const requests: FormData[] = []
  const before = { type: 'text', text: '已送达' }
  const after = { type: 'text', text: '请查收' }
  await page.route('**' + photoPath + '*', route => route.fulfill({ contentType: 'image/png', body: image }))
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, async route => {
    requests.push(await formData(route.request()))
    if (requests.length === 1) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '图文发送失败' } })
    const photos = [11, 12].map(photo)
    return result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), content: [before, ...photos, after] })
  })
  const editor = await openThread(page)
  const files = ['a.png', 'b.png', 'c.png'].map(name => ({ name, mimeType: 'image/png', buffer: image }))
  await editor.fill('已送达请查收')
  for (let i = 0; i < after.text.length; i++) await editor.press('ArrowLeft')
  const picker = page.waitForEvent('filechooser')
  await button(page, '选择图片').click()
  await (await picker).setFiles(files)
  const previews = editor.getByAltText('待发送图片')
  assert.equal(await previews.count(), 3)
  await editor.press('Control+z')
  assert.equal(await previews.count(), 0)
  await editor.press('Control+Shift+z')
  assert.equal(await previews.count(), 3)
  await button(page, '移除图片').nth(1).click()
  await editor.press('Enter')
  await page.getByText('图文发送失败').waitFor()
  assert.equal(await editor.textContent(), '已送达请查收')
  assert.equal(await button(page, '移除图片').count(), 2)
  await button(page, '发送').click()
  await page.getByText('请查收', { exact: true }).waitFor()
  assert.equal(await editor.textContent(), '')
  assert.equal(await button(page, '移除图片').count(), 0)
  await waitForPhotos(page, 2)
  assert.equal(requests.length, 2)
  for (const form of requests) {
    assert.deepEqual(await messageData(form), { content: [before, { type: 'image', index: 0 }, { type: 'image', index: 1 }, after] })
    assert.deepEqual(form.getAll('files').map(file => file instanceof File && file.name), ['a.png', 'c.png'])
  }
})

browserTest('私信粘贴图片后可继续输入，退格只删除光标前的图片', async page => {
  const editor = await openThread(page)
  await editor.fill('现场')
  await pasteImage(editor)
  const preview = editor.getByAltText('待发送图片')
  await preview.waitFor()
  await page.keyboard.insertText('照片')
  await editor.press('ArrowLeft')
  await editor.press('ArrowLeft')
  await editor.press('Backspace')
  assert.equal(await preview.count(), 0)
  assert.equal(await editor.textContent(), '现场照片')
})

browserTest('私信会话区接收外部图片，离开或放下后收起提示，保留正文光标位置', async page => {
  const editor = await openThread(page)
  await editor.fill('现场照片')
  await editor.press('ArrowLeft')
  await editor.press('ArrowLeft')
  const dataTransfer = await imageTransfer(page, image)
  const history = page.locator('.chat-history')
  const prompt = page.getByText('松开添加图片')
  await history.dispatchEvent('dragenter', { dataTransfer })
  await prompt.waitFor()
  await history.dispatchEvent('dragleave', { dataTransfer })
  await prompt.waitFor({ state: 'hidden' })
  await history.dispatchEvent('dragover', { dataTransfer })
  await prompt.waitFor()
  await history.dispatchEvent('drop', { dataTransfer })
  await prompt.waitFor({ state: 'hidden' })
  await editor.getByAltText('待发送图片').waitFor()
  await page.keyboard.insertText('的')
  assert.equal(await editor.textContent(), '现场的照片')
})

browserTest('私信拖动、剪切粘贴图片后按新顺序发送原文件', async page => {
  const editor = await openThread(page)
  await editor.fill('图示')
  const files = ['a.png', 'b.png'].map(name => ({ name, mimeType: 'image/png', buffer: image }))
  await page.locator('input[type=file]').setInputFiles(files)
  const photos = editor.getByAltText('待发送图片')
  await photos.last().dragTo(editor, { targetPosition: { x: 3, y: 20 } })
  assert.equal(await photos.count(), 2)
  await photos.first().click()
  await page.keyboard.press('Control+x')
  assert.equal(await photos.count(), 1)
  await page.keyboard.press('Home')
  await page.keyboard.press('Control+v')
  assert.equal(await photos.count(), 2)
  await page.keyboard.press('Control+a')
  await page.keyboard.press('Control+x')
  assert.equal(await photos.count(), 0)
  await page.keyboard.press('Control+v')
  assert.equal(await photos.count(), 2)
  assert.equal(await editor.textContent(), '图示')
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, route =>
    result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), content: [{ type: 'text', text: '图示' }] }))
  const request = page.waitForRequest(`**/api/v1/conversations/${uuid(3)}/messages`)
  await button(page, '发送').click()
  const form = await formData(await request)
  assert.deepEqual(await messageData(form), { content: [
    { type: 'image', index: 0 }, { type: 'text', text: '图示' }, { type: 'image', index: 1 }
  ] })
  assert.deepEqual(form.getAll('files').map(file => file instanceof File && file.name), ['b.png', 'a.png'])
})

browserTest('窄屏私信累计最多九张图片，纯图片合并展示且不带气泡底色', async page => {
  await page.setViewportSize({ width: 390, height: 844 })
  const photos = Array.from({ length: 9 }, (_, i) => photo(i + 1))
  await page.route('**' + photoPath + '*', route => route.fulfill({ contentType: 'image/png', body: image }))
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, async route => {
    const form = await formData(route.request())
    assert.equal(form.getAll('files').length, 9)
    assert.deepEqual((await messageData(form)).content, photos.map((_, index) => ({ type: 'image', index })))
    return result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), content: photos })
  })
  const editor = await openThread(page)
  await editor.fill('  ')
  const picker = page.locator('input[type=file]')
  const files = photos.map(({ fileId }) => ({ name: fileId + '.png', mimeType: 'image/png', buffer: image }))
  await picker.setInputFiles(files.slice(0, 8))
  await picker.setInputFiles(files.slice(0, 2))
  await page.getByText('每条私信最多发送 9 张图片').waitFor()
  assert.equal(await button(page, '移除图片').count(), 8)
  await picker.setInputFiles(files[8])
  assert.ok(await button(page, '选择图片').isDisabled())
  const history = page.locator('.chat-history')
  const dataTransfer = await imageTransfer(page, image)
  await history.dispatchEvent('dragenter', { dataTransfer })
  assert.ok(await page.getByText('松开添加图片').isHidden())
  await history.dispatchEvent('drop', { dataTransfer })
  await button(page, '发送').click()
  await waitForPhotos(page, 9)
  const group = page.locator('.msg-bubble')
  assert.equal(await group.count(), 1)
  assert.equal(await group.getByAltText('私信图片').count(), 9)
  assert.equal(await group.evaluate(el => getComputedStyle(el).backgroundColor), 'rgba(0, 0, 0, 0)')
  assert.ok(await group.evaluate(el => el.scrollWidth <= el.clientWidth))
})

browserTest('前一张私信图片延迟加载时，预览停留在选中的图片且能按原顺序切换', async page => {
  const content = [1, 2, 3].map(photo)
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages?*`, route => result(route, {
    items: [{ id: uuid(2), sequence: 1, senderId: uuid(4), conversationId: uuid(3), content }], hasMore: false
  }))
  let release!: () => void
  const first = new Promise<void>(resolve => { release = resolve })
  await page.route('**' + photoPath + '*', async route => {
    if (route.request().url().endsWith(content[0].imageUrl)) await first
    await route.fulfill({ contentType: 'image/png', body: image })
  })
  await openThread(page)
  const group = page.locator('.msg-bubble')
  const second = group.getByAltText('私信图片 2')
  const third = group.getByAltText('私信图片 3')
  const loaded = group.locator('img[src^="blob:"]')
  await second.and(loaded).waitFor()
  assert.equal(await group.getByAltText('私信图片 1').and(loaded).count(), 0)
  const src = await second.getAttribute('src')
  await second.click()
  const viewer = page.locator('.el-image-viewer__wrapper')
  await viewer.locator('img:visible').waitFor()
  assert.equal(await viewer.locator('img:visible').getAttribute('src'), src)
  release()
  await waitForPhotos(page, 3)
  assert.equal(await viewer.locator('img:visible').getAttribute('src'), src)
  await page.keyboard.press('ArrowRight')
  assert.equal(await viewer.locator('img:visible').getAttribute('src'), await third.getAttribute('src'))
  await page.keyboard.press('ArrowRight')
  assert.equal(await viewer.locator('img:visible').getAttribute('src'), await group.getByAltText('私信图片 1').getAttribute('src'))
  await page.keyboard.press('Escape')
  await viewer.waitFor({ state: 'hidden' })
})

browserTest('大写 UUID 链接打开的私信会话能收到小写 UUID 的实时消息', async page => {
  const conversationId = uuid(42)
  const message = { id: uuid(1), sequence: 1, conversationId, senderId: uuid(4), content: [{ type: 'text', text: '收到实时消息' }] }
  await page.route(new RegExp(`/conversations/${conversationId}/read$`, 'i'), route =>
    result(route, { id: conversationId, peerUserId: uuid(4), peerNickname: '小林' }))
  await page.routeWebSocket('**/ws/chat?*', socket => {
    socket.onMessage(value => {
      if (JSON.parse(String(value)).type === 'PRESENCE') {
        socket.send(JSON.stringify({ type: 'MESSAGE', conversationId, sequence: 1, actorId: uuid(4), message }))
      }
    })
  })
  await page.goto(`/messages/${conversationId.toUpperCase()}`)
  await page.getByText(message.content[0]!.text, { exact: true }).waitFor()
})

browserTest('断线后使用新票据重连，按游标补拉漏收消息，与实时推送按 ID 去重并按会话序号排序', async page => {
  const sockets: WebSocketRoute[] = []
  const tickets: string[] = []
  const cursors: string[] = []
  const message = (sequence: number) => ({ id: uuid(100 - sequence), sequence, senderId: uuid(4), conversationId: uuid(3), content: [{ type: 'text', text: '私信编号' + sequence }] })
  await page.route('**/api/v1/chat/ws-ticket', route => result(route, { ticket: 'ticket-' + (tickets.length + 1) }))
  await page.routeWebSocket('**/ws/chat?*', socket => {
    tickets.push(new URL(socket.url()).searchParams.get('ticket')!)
    sockets.push(socket)
    socket.onMessage(value => {
      if (JSON.parse(String(value)).type === 'PRESENCE') {
        socket.send(JSON.stringify({ type: 'PRESENCE', userId: uuid(4), conversationId: uuid(3), online: true }))
      }
    })
  })
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages?*`, route => {
    const after = new URL(route.request().url()).searchParams.get('afterSequence')
    if (!after) return result(route, { items: [message(10)], hasMore: false })
    if (sockets.length < 2) return result(route, { items: [], hasMore: false })
    cursors.push(after)
    return result(route, after === '10' ? { items: [message(11)], hasMore: true }
      : { items: [message(12)], hasMore: false })
  })
  const editor = await openThread(page)
  await page.getByText('私信编号10').waitFor()
  await editor.fill('还没发出')
  await page.getByText('在线', { exact: true }).waitFor()
  await sockets[0].close({ code: 1001 })
  await page.getByText('私信编号12').waitFor()
  assert.deepEqual(cursors.slice(0, 2), ['10', '11'])
  assert.deepEqual(tickets, ['ticket-1', 'ticket-2'])
  const send = (sequence: number) => sockets[1].send(JSON.stringify({ type: 'MESSAGE', conversationId: uuid(3), sequence, message: message(sequence) }))
  send(12)
  send(13)
  await page.getByText('私信编号13').waitFor()
  assert.deepEqual(await page.getByText(/^私信编号/).allTextContents(), ['私信编号10', '私信编号11', '私信编号12', '私信编号13'])
  assert.equal(await editor.innerText(), '还没发出')
})

browserTest('按序号加载更早的私信，迟到的已读回执不会回退', async page => {
  const sockets: WebSocketRoute[] = []
  const conversationId = uuid(3)
  const message = (sequence: number) => ({
    id: uuid(100 - sequence), conversationId, sequence, senderId: uuid(2), content: [{ type: 'text', text: '我的消息' + sequence }]
  })
  await page.route('**/api/v1/chat/ws-ticket', route => result(route, { ticket: 'test' }))
  await page.routeWebSocket('**/ws/chat?*', socket => {
    sockets.push(socket)
    socket.onMessage(value => {
      if (JSON.parse(String(value)).type === 'PRESENCE') {
        socket.send(JSON.stringify({ type: 'PRESENCE', conversationId, userId: uuid(4), online: true }))
      }
    })
  })
  await page.route(`**/api/v1/conversations/${conversationId}/messages?*`, route => {
    const params = new URL(route.request().url()).searchParams
    if (params.has('afterSequence')) return result(route, { items: [], hasMore: false })
    if (params.get('beforeSequence') === '2') return result(route, { items: [message(1)], hasMore: false })
    return result(route, { items: [message(2), message(3)], hasMore: true })
  })
  await openThread(page)
  await page.getByText('在线', { exact: true }).waitFor()
  await button(page, '加载更早的消息').click()
  await page.getByText('我的消息1').waitFor()
  for (const sequence of [2, 1]) {
    sockets[0].send(JSON.stringify({ type: 'READ', conversationId, actorId: uuid(4), sequence, message: null }))
  }
  const read = page.getByRole('article', { name: '我', exact: true }).filter({ hasText: '已读' })
  await read.nth(1).waitFor()
  assert.deepEqual(await read.locator('p').allTextContents(), ['我的消息1', '我的消息2'])
})

browserTest('全部私信标为已读后重新获取总数并禁用已读操作', async page => {
  const writes: string[] = []
  await page.route('**/api/v1/conversations/unread-count', route => result(route, { unreadCount: writes.length ? 0 : 2 }))
  await page.route('**/api/v1/conversations/read-all', route => {
    writes.push(route.request().method())
    return result(route, null)
  })
  await page.goto('/messages')
  const menu = button(page, '更多私信操作')
  const read = page.getByRole('menuitem', { name: '全部私信标为已读' })
  await menu.click()
  await read.click()
  await page.getByText('全部私信已标为已读').waitFor()
  await menu.click()
  assert.ok(await read.isDisabled())
  assert.deepEqual(writes, ['POST'])
})

browserTest('通知流断开后重新订阅并刷新列表，新通知可单独标记和删除', async page => {
  let connections = 0
  const writes: string[] = []
  await page.route('**/api/v1/notifications/stream', route => {
    connections++
    if (connections > 2) return route.fulfill({ status: 403 })
    return route.fulfill({ contentType: 'text/event-stream', body: 'event: connected\ndata: ok\n\n' })
  })
  await page.route('**/api/v1/notifications/read-all', route => result(route, { updatedIds: [] }))
  await page.route('**/api/v1/notifications?*', route => {
    const items = connections >= 2 && !writes.includes('DELETE')
      ? [{ id: uuid(9), type: 'WELCOME', title: '重连后收到的通知', readAt: writes.length ? '2026-01-02T15:00:00' : undefined }]
      : []
    return result(route, { items, total: items.length })
  })
  await page.route(`**/api/v1/notifications/${uuid(9)}/read`, route => {
    writes.push(route.request().method())
    return result(route, null)
  })
  await page.route(`**/api/v1/notifications/${uuid(9)}`, route => {
    writes.push(route.request().method())
    return result(route, null)
  })
  await page.goto('/messages?tab=notifications')
  await page.getByText('还没有通知').waitFor()
  const notice = button(page, '重连后收到的通知')
  await notice.click()
  await page.getByRole('button', { name: '重连后收到的通知', disabled: true }).waitFor()
  await button(page, '更多操作').click()
  await page.getByRole('menuitem', { name: '删除通知' }).click()
  await button(page.getByRole('dialog'), '删除').click()
  await page.getByText('还没有通知').waitFor()
  assert.deepEqual(writes, ['POST', 'DELETE'])
})
