import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { Page, WebSocketRoute } from 'playwright'
import { browserTest, button, formData, image, result } from './fixture'

async function openThread(page: Page) {
  await page.route(`**/api/v1/conversations/${uuid(3)}/read`, route => result(route, { id: uuid(3), peerUserId: uuid(4), peerNickname: '小林' }))
  await page.route(`**/api/v1/blocks/check/${uuid(4)}`, route => result(route, { blocked: false }))
  await page.goto(`/workspace/messages/${uuid(3)}`)
  const editor = page.getByLabel('私信消息')
  await editor.waitFor()
  return editor
}

browserTest('私信图片已发送但文字失败时只重试文字，支持换行和回车发送', async page => {
  const photos: FormData[] = []
  const texts: unknown[] = []
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages/image`, async route => {
    photos.push(await formData(route.request()))
    return result(route, { id: uuid(1), sequence: 1, senderId: uuid(2), conversationId: uuid(3), type: 'IMAGE', imageUrl: '/api/v1/test-image' })
  })
  await page.route('**/api/v1/test-image', route => route.fulfill({ contentType: 'image/png', body: image }))
  await page.route(`**/api/v1/conversations/${uuid(3)}/messages`, route => {
    texts.push(route.request().postDataJSON())
    if (texts.length === 1) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '文字发送失败' } })
    return result(route, { id: uuid(2), sequence: 2, senderId: uuid(2), conversationId: uuid(3), type: 'TEXT', content: '已送达\n请查收' })
  })
  const editor = await openThread(page)
  await page.locator('input[type=file]').setInputFiles({ name: 'chat.png', mimeType: 'image/png', buffer: image })
  await editor.fill('已送达')
  await editor.press('Shift+Enter')
  await editor.pressSequentially('请查收')
  await editor.press('Enter')
  await page.getByText('文字发送失败').waitFor()
  assert.equal(await editor.inputValue(), '已送达\n请查收')
  assert.equal(await button(page, '移除图片').count(), 0)
  await button(page, '发送').click()
  await page.getByText('已送达 请查收', { exact: true }).waitFor()
  assert.equal(await editor.inputValue(), '')
  assert.equal(photos.length, 1)
  const file = photos[0].get('file')
  assert.ok(file instanceof File)
  assert.deepEqual(Buffer.from(await file.arrayBuffer()), image)
  assert.deepEqual(texts, [{ content: '已送达\n请查收' }, { content: '已送达\n请查收' }])
})

browserTest('大写 UUID 链接打开的私信会话能收到小写 UUID 的实时消息', async page => {
  const conversationId = uuid(42)
  const message = { id: uuid(1), sequence: 1, conversationId, senderId: uuid(4), type: 'TEXT', content: '收到实时消息' }
  await page.route(new RegExp(`/conversations/${conversationId}/read$`, 'i'), route =>
    result(route, { id: conversationId, peerUserId: uuid(4), peerNickname: '小林' }))
  await page.routeWebSocket('**/ws/chat?*', socket => {
    socket.onMessage(value => {
      if (JSON.parse(String(value)).type === 'PRESENCE') {
        socket.send(JSON.stringify({ type: 'MESSAGE', conversationId, sequence: 1, actorId: uuid(4), message }))
      }
    })
  })
  await page.goto(`/workspace/messages/${conversationId.toUpperCase()}`)
  await page.getByText(message.content, { exact: true }).waitFor()
})

browserTest('断线后使用新票据重连，按游标补拉漏收消息，与实时推送按 ID 去重并按会话序号排序', async page => {
  const sockets: WebSocketRoute[] = []
  const tickets: string[] = []
  const cursors: string[] = []
  const message = (sequence: number) => ({ id: uuid(100 - sequence), sequence, senderId: uuid(4), conversationId: uuid(3), type: 'TEXT', content: '私信编号' + sequence })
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
  assert.equal(await editor.inputValue(), '还没发出')
})

browserTest('按序号加载更早的私信，迟到的已读回执不会回退', async page => {
  const sockets: WebSocketRoute[] = []
  const conversationId = uuid(3)
  const message = (sequence: number) => ({
    id: uuid(100 - sequence), conversationId, sequence, senderId: uuid(2), type: 'TEXT', content: '我的消息' + sequence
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
  await page.goto('/workspace/messages')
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
  await page.goto('/workspace/messages/notifications')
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
