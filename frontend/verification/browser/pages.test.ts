import assert from 'node:assert/strict'
import { after, afterEach, before, beforeEach, it } from 'node:test'
import { chromium, type Browser, type Page, type Route } from 'playwright'
import { preview, type PreviewServer } from 'vite'

let server: PreviewServer
let browser: Browser
let page: Page

const me = { id: 2, userId: 2, role: 'USER', nickname: '小陈', verified: true }
const token = 'test.' + btoa(JSON.stringify({ sub: '2', sid: 'test', role: me.role, verified: true })) + '.test'
const post = { id: 1, authorId: 2, authorName: me.nickname, title: '同学们在哪里自习', content: '有没有推荐的地方？',
  status: 'PUBLISHED', viewerLiked: false, viewerMarked: false, likeCount: 3, markCount: 0, replyCount: 0 }
const result = (route: Route, data: unknown) => route.fulfill({ json: { code: 'SUCCESS', data } })
const fixtures: Record<string, unknown> = {
  '/auth/refresh': { accessToken: token }, '/auth/csrf': 'test', '/users/me': me,
  '/users/me/profile': me, '/users/2/profile': me, '/users/2': me, '/chat/ws-ticket': { ticket: 'test' },
  '/posts/tags/recommended': [], '/points': { balance: 80, frozenBalance: 0 }
}

before(async () => {
  server = await preview({ preview: { host: '127.0.0.1', port: 0, open: false, proxy: {} } })
  browser = await chromium.launch()
})
after(async () => {
  await browser?.close()
  await server?.close()
})
beforeEach(async () => {
  const context = await browser.newContext({ baseURL: server.resolvedUrls!.local[0], locale: 'zh-CN' })
  context.setDefaultTimeout(5000)
  await context.routeWebSocket('**/*', () => {})
  await context.route('**/api/v1/**', route => {
    const path = new URL(route.request().url()).pathname.slice('/api/v1'.length)
    return result(route, fixtures[path] ?? (path.endsWith('-count') ? 0 : { items: [], total: 0, page: 1, size: 20 }))
  })
  page = await context.newPage()
})
afterEach(async () => { await page.context().close() })

it('个人主页追加第二页时保留第一页的点赞和收藏', async () => {
  await page.route('**/api/v1/users/me/posts?*', route => {
    const current = Number(new URL(route.request().url()).searchParams.get('page'))
    const items = Array.from({ length: 12 }, (_, i) => ({ ...post, id: (current - 1) * 12 + i + 1 }))
    return result(route, { items, page: current, total: 24, size: 12 })
  })
  await page.route('**/api/v1/posts/1/interactions', route => result(route, { id: 1 }))
  await page.goto('/users/2')
  const likes = page.locator('button[aria-label^="点赞"]')
  const marks = page.locator('button[aria-label^="收藏"]')
  await likes.first().click()
  await marks.first().click()
  await page.locator('button[aria-pressed="true"][aria-label^="收藏"]').first().waitFor()
  await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight))
  await likes.nth(12).waitFor()
  assert.equal(await likes.first().getAttribute('aria-pressed'), 'true')
  assert.equal(await likes.first().innerText(), '4')
  assert.equal(await marks.first().getAttribute('aria-pressed'), 'true')
})

it('帖子点赞成功后读取详情遇到临时错误，重试仍保留评论草稿', async () => {
  let reads = 0
  await page.route('**/api/v1/posts/1', route => ++reads === 2
    ? route.fulfill({ status: 500, json: { message: '临时错误', code: 'INTERNAL_ERROR' } })
    : result(route, { post: { ...post, likeCount: reads === 1 ? 3 : 4 }, likedByCurrentUser: reads > 1 }))
  await page.route('**/api/v1/posts/1/interactions', route => result(route, { id: 1 }))
  await page.goto('/posts/1')
  const draft = page.locator('textarea[aria-label="写评论"]')
  await draft.fill('我一般在图书馆三楼')
  await page.getByRole('button', { name: /^点赞/ }).first().click()
  await page.getByText('重新加载', { exact: true }).click()
  await page.locator('[data-tip="取消点赞"]').waitFor()
  assert.equal(await draft.inputValue(), '我一般在图书馆三楼')
})

it('通知定位到楼内回复后，收起再展开仍可继续编辑', async () => {
  const children = [11, 12, 13].map(id => ({ id, rootReplyId: 7, authorId: 3, content: '回复' + id }))
  const root = { id: 7, authorId: 3, content: '三楼', childCount: 3, childPreview: children.slice(0, 2) }
  await page.route('**/api/v1/posts/1', route => result(route, { post }))
  await page.route('**/api/v1/posts/1/replies?*', route => result(route, { items: [root], total: 1 }))
  await page.route('**/api/v1/posts/1/replies/13/location', route =>
    result(route, { rootId: 7, rootOffset: 0, childOffset: 2 }))
  await page.route('**/api/v1/posts/1/replies/7/children?*', route => result(route, { items: children, total: 3 }))
  await page.goto('/posts/1?reply=13&compose=1')
  const draft = page.locator('#reply-13 textarea')
  await draft.fill('我也在三楼')
  await page.locator('.thread-actions').getByText('收起').click()
  await page.getByText('展开剩余 1 条回复').click()
  await page.locator('#reply-13').getByRole('button', { name: '回复', exact: true }).click()
  assert.equal(await draft.inputValue(), '我也在三楼')
})

it('刷新时帖子已不可见，不再显示原帖和编辑器', async () => {
  let removed = false
  await page.route('**/api/v1/posts/1', route => removed
    ? route.fulfill({ status: 404, json: { message: '帖子已删除' } })
    : result(route, { post }))
  await page.route('**/api/v1/posts/1/interactions', route => result(route, { id: 1 }))
  await page.goto('/posts/1')
  await page.locator('textarea[aria-label="写评论"]').fill('三楼')
  removed = true
  await page.locator('[data-tip="点赞"]').click()
  await page.getByText('这篇帖子已不可见').waitFor()
  assert.equal(await page.getByText(post.title).count(), 0)
  assert.equal(await page.locator('textarea').count(), 0)
})

it('在另一标签页取消招募后，积分页和头像卡片显示一致的余额', async () => {
  const context = page.context()
  let frozen = 10
  await context.route('**/api/v1/points', route => result(route, { balance: 80 - frozen, frozenBalance: frozen }))
  await context.route('**/api/v1/tasks/1', route => result(route, {
    id: 1, title: '帮忙搬桌子', category: 'ERRAND', requesterId: 2, myRole: 'REQUESTER',
    rewardType: 'ONLINE', rewardAmount: 10, matchingMode: 'DIRECT_ACCEPT', deadline: '2099-03-05T12:00:00',
    escrowStatus: frozen ? 'FROZEN' : 'REFUNDED', status: frozen ? 'OPEN' : 'CANCELLED'
  }))
  await context.route('**/api/v1/tasks/1/cancel', route => {
    frozen = 0
    return result(route, null)
  })
  let frozenRequests = 0
  await context.route('**/api/v1/users/me/frozen-tasks?*', route => {
    frozenRequests++
    return result(route, { items: [], total: 0 })
  })
  await page.goto('/workspace/points?panel=frozen')
  const wallet = page.getByLabel('积分余额')
  await wallet.getByText('70', { exact: true }).waitFor()
  const other = await context.newPage()
  await other.goto('/tasks/1')
  await other.getByLabel('更多任务操作').first().click()
  await other.getByText('取消招募', { exact: true }).first().click()
  await other.getByRole('button', { name: '取消招募', exact: true }).last().click()
  await other.getByText('已取消', { exact: false }).first().waitFor()
  await page.bringToFront()
  await wallet.getByText('80', { exact: true }).waitFor()
  await page.locator('.avatar-link').hover()
  await page.locator('.personal-panel').getByText('80', { exact: true }).waitFor()
  assert.deepEqual(await wallet.locator('strong').allTextContents(), ['80', '0'])
  assert.equal(frozenRequests, 2)
})

it('头像卡片签到后，当前积分页同时更新余额和签到按钮', async () => {
  await page.route('**/api/v1/points/check-ins', route =>
    result(route, { balance: 85, frozenBalance: 0, checkedInToday: true }))
  await page.goto('/workspace/points')
  const wallet = page.getByLabel('积分余额')
  await wallet.getByText('80', { exact: true }).waitFor()
  await page.locator('.avatar-link').hover()
  await page.getByRole('button', { name: '签到领 5 积分' }).click()
  await wallet.getByText('85', { exact: true }).waitFor()
  assert.ok(await wallet.getByRole('button', { name: '今日已签到' }).isDisabled())
})
