import { uuid } from '../uuid'
import type { Schema } from '@/api/types'
import assert from 'node:assert/strict'
import { after, it } from 'node:test'
import { chromium, type Browser, type BrowserContextOptions, type Page, type Route, type Locator, type Request } from 'playwright'
import { preview, type PreviewServer } from 'vite'

let server: PreviewServer
let browser: Browser

export const me = { id: uuid(2), userId: uuid(2), role: 'USER', nickname: '小陈', verified: true }
export const token = 'test.' + btoa(JSON.stringify({ sub: uuid(2), sid: 'test', role: me.role, verified: true })) + '.test'
export const image = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+yWhsAAAAASUVORK5CYII=', 'base64')

export function imageTransfer(page: Page, ...images: Buffer[]) {
  return page.evaluateHandle(files => {
    const data = new DataTransfer()
    files.forEach((bytes, i) => data.items.add(new File([new Uint8Array(bytes)], i + '.png', { type: 'image/png' })))
    return data
  }, images.map(file => [...file]))
}

export async function pasteImage(input: Locator, file: Buffer = image) {
  const clipboard = await imageTransfer(input.page(), file)
  await input.evaluate((el, clipboardData) => {
    el.dispatchEvent(new ClipboardEvent('paste', { clipboardData, bubbles: true, cancelable: true }))
  }, clipboard)
}

export const post = {
  id: uuid(1), authorId: uuid(2), authorName: me.nickname, authorAvatarUrl: null, title: '同学们在哪里自习', content: '有没有推荐的地方？',
  status: 'PUBLISHED', viewerLiked: false, viewerMarked: false, likeCount: 3, markCount: 0, replyCount: 0,
  coverUrl: null, imageCount: 0, tags: [], pinnedReplyId: null,
  createdAt: '2026-12-13T12:00:00', updatedAt: '2026-12-13T12:00:00'
} satisfies Schema<'PostView'>
export const result = (route: Route, data: unknown) => route.fulfill({
  json: { code: 'SUCCESS', message: '成功', data, meta: { requestId: 'fixture', timestamp: '2026-12-13T12:00:00Z' } }
})
const fixtures: Record<string, unknown> = {
  '/auth/refresh': { accessToken: token }, '/auth/csrf': 'test', '/users/me': me,
  '/users/me/profile': me, [`/users/${uuid(2)}/profile`]: me, [`/users/${uuid(2)}`]: me, '/chat/ws-ticket': { ticket: 'test' },
  '/posts/tags/recommended': [], '/points': { balance: 80, frozenBalance: 0 }
}

after(async () => {
  await browser?.close()
  await server?.close()
})

export function siteUrl(path = '/') {
  return new URL(path, server.resolvedUrls!.local[0]).href
}

export function browserTest(name: string, run: (page: Page) => Promise<void>, options: BrowserContextOptions = {}) {
  it(name, async t => {
    server ??= await preview({ preview: { host: '127.0.0.1', port: 0, open: false, proxy: {} } })
    browser ??= await chromium.launch()
    const context = await browser.newContext({ baseURL: siteUrl(), locale: 'zh-CN', ...options })
    t.after(() => context.close())
    context.setDefaultTimeout(8000)
    const errors: Error[] = []
    const unexpected: string[] = []
    context.on('weberror', event => errors.push(event.error()))
    await context.routeWebSocket('**/*', () => {})
    await context.route('**/api/v1/**', route => {
      const path = new URL(route.request().url()).pathname.slice('/api/v1'.length)
      const method = route.request().method()
      if (method === 'POST' && path === '/notifications/read-all') return result(route, { updatedIds: [] })
      if (method !== 'GET' && !(method === 'POST' && ['/auth/refresh', '/chat/ws-ticket'].includes(path))) {
        unexpected.push(method + ' ' + path)
        return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '测试未声明此写请求' } })
      }
      return result(route, fixtures[path] ?? (path.endsWith('-count') ? 0 : { items: [], total: 0, page: 1, size: 20 }))
    })
    await run(await context.newPage())
    assert.deepEqual(unexpected, [], '存在未声明的写请求')
    assert.deepEqual(errors, [], '页面出现未处理的异常')
  })
}

export async function mockOpenDispute(page: Page) {
  const detail = { dispute: { id: uuid(3), taskId: uuid(1), status: 'OPEN', handlerId: uuid(9) }, evidenceVersion: 4 }
  await page.route(`**/api/v1/disputes/${uuid(3)}`, route => result(route, detail))
  await page.route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, {
    id: uuid(1), title: '帮忙搬桌子', requesterId: uuid(2), myRole: 'REQUESTER', providerId: uuid(4), providerName: '小林',
    rewardType: 'ONLINE', rewardAmount: 10, escrowStatus: 'FROZEN', status: 'DISPUTED'
  }))
  return detail
}

export const button = (root: Page | Locator, name: string) => root.getByRole('button', { name, exact: true })

export function conflict(route: Route) {
  return route.fulfill({ status: 409, json: { code: 'RESOURCE_CONFLICT', message: '数据已更新' } })
}

export function formData(request: Request) {
  return new Response(new Uint8Array(request.postDataBuffer()!), { headers: request.headers() }).formData()
}
