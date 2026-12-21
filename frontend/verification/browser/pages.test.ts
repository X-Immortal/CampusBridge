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

it('混合信息流中，同编号的任务和帖子分别保留任务链接和帖子互动', async () => {
  const items = [
    { itemType: 'TASK', sourceId: 1, status: 'OPEN', title: '帮忙搬桌子', rewardType: 'ONLINE', rewardAmount: 10 },
    { ...post, itemType: 'POST', sourceId: 1, summary: post.content, tags: ['图书馆'] }
  ]
  await page.route('**/api/v1/content?*', route => result(route, { items, total: items.length }))
  await page.route('**/api/v1/posts/1/interactions', route => result(route, { id: 1 }))
  await page.goto('/')
  const task = page.getByRole('article').filter({ hasText: '帮忙搬桌子' })
  const article = page.getByRole('article').filter({ hasText: post.title })
  assert.equal(await task.getByRole('link', { name: '帮忙搬桌子' }).getAttribute('href'), '/tasks/1')
  assert.equal(await task.getByRole('button', { name: /点赞|收藏/ }).count(), 0)
  await article.getByRole('button', { name: '点赞，当前 3' }).click()
  await article.getByRole('button', { name: '点赞，当前 4', pressed: true }).waitFor()
  assert.equal(await article.getByRole('link', { name: '查看 0 条评论' }).getAttribute('href'), '/posts/1#post-replies')
  await article.getByRole('button', { name: '#图书馆' }).click()
  await page.waitForURL(url => url.searchParams.get('tag') === '图书馆')
})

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

for (const flow of ['注册', '重置密码', '修改密码']) {
  it(`${flow}校验两次密码并仅提交对应凭据`, async () => {
    const password = 'Campus2026'
    const email = 'student@example.test'
    const register = flow === '注册'
    const editing = flow === '修改密码'
    const endpoint = register ? 'register' : 'password'
    const action = editing ? '确认修改' : flow
    let submitted: unknown
    await page.route(editing ? '**/api/v1/account/password' : `**/api/v1/auth/${endpoint}/confirm`, route => {
      submitted = route.request().postDataJSON()
      return result(route, null)
    })
    if (editing) {
      await page.goto('/workspace/profile?section=password')
      await page.getByLabel('当前密码', { exact: true }).fill('Previous123')
    } else {
      await page.route(`**/api/v1/auth/${endpoint}/verify-code`, route =>
        result(route, register ? { registrationToken: 'test' } : { resetToken: 'test' }))
      await page.goto(register ? '/register' : '/reset-password')
      assert.equal(await page.locator('input[type=password]').count(), 0)
      await page.getByLabel('邮箱', { exact: true }).fill(email)
      await page.getByLabel('邮箱验证码').fill('123456')
      await page.getByRole('button', { name: '下一步' }).click()
      await page.locator('input[autocomplete="new-password"]:focus').waitFor()
    }
    const fields = page.locator('input[autocomplete="new-password"]')
    const submit = page.getByRole('button', { name: action, exact: true })
    await fields.first().fill(password)
    await fields.last().fill('Different123')
    await submit.click()
    await page.getByText('两次输入的密码不一致').waitFor()
    assert.equal(submitted, undefined)
    await fields.last().fill(password)
    await submit.click()
    if (editing) await page.waitForURL('**/workspace/profile?section=security')
    else await page.waitForURL('**/auth')
    assert.deepEqual(submitted, editing ? { oldPassword: 'Previous123', newPassword: password }
      : register ? { email, password, registrationToken: 'test' } : { email, newPassword: password, resetToken: 'test' })
  })
}

it('资料编辑和头像卡片共用一次查询，上传头像及跨页同步保留未保存的昵称', async () => {
  const context = page.context()
  let reads = 0
  let profile = { ...me, avatarUrl: '' }
  await context.route('**/api/v1/users/me/profile', route => {
    if (route.request().method() === 'PUT') profile = { ...profile, ...route.request().postDataJSON() }
    else reads++
    return result(route, profile)
  })
  const image = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+yWhsAAAAASUVORK5CYII=', 'base64')
  await context.route('**/api/v1/users/me/avatar', route => {
    profile.avatarUrl = '/api/v1/users/2/avatar'
    return result(route, { avatarUrl: profile.avatarUrl })
  })
  await context.route('**/api/v1/users/2/avatar', route => route.fulfill({ body: image, contentType: 'image/png' }))
  await page.goto('/workspace/profile')
  const nickname = page.getByRole('textbox', { name: '昵称' })
  await nickname.fill('还在编辑')
  await page.locator('input[type=file]').setInputFiles({ name: 'avatar.png', mimeType: 'image/png', buffer: image })
  await page.getByRole('button', { name: '确认更换头像' }).click()
  await page.locator('.avatar-link img').waitFor()
  assert.equal(await nickname.inputValue(), '还在编辑')
  assert.equal(reads, 1)

  const other = await context.newPage()
  await other.goto('/workspace/profile')
  await other.getByRole('textbox', { name: '昵称' }).fill('小陈同学')
  await other.getByRole('button', { name: '保存个人资料' }).click()
  await other.getByLabel('我的个人主页').hover()
  await other.getByText('小陈同学', { exact: true }).waitFor()
  await page.bringToFront()
  await page.getByLabel('我的个人主页').hover()
  await page.getByText('小陈同学', { exact: true }).waitFor()
  assert.equal(await nickname.inputValue(), '还在编辑')
  assert.equal(reads, 3)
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

it('主页关注后在同一作者的两张卡片同步，拉黑后恢复未关注状态', async () => {
  const context = page.context()
  let following = false
  let blocked = false
  const author = { authorId: 4, authorName: '小林', viewerFollowsAuthor: false }
  const items = [
    { ...author, itemType: 'TASK', sourceId: 7, status: 'OPEN', title: '借一把伞' },
    { ...post, ...author, itemType: 'POST', sourceId: 1 }
  ]
  await context.route('**/api/v1/content?*', route => result(route, { items, total: 2 }))
  await context.route('**/api/v1/users/4/profile', route =>
    result(route, { userId: 4, nickname: '小林', followedByCurrentUser: following }))
  await context.route('**/api/v1/users/4/follow', route => {
    following = route.request().method() === 'POST'
    return result(route, null)
  })
  await context.route('**/api/v1/blocks/check/4', route => result(route, { blocked }))
  await context.route('**/api/v1/blocks/4', route => {
    blocked = route.request().method() === 'POST'
    if (blocked) following = false
    return result(route, { blocked })
  })
  await page.goto('/')
  const buttons = page.getByRole('button', { name: '关注小林' })
  await buttons.nth(1).waitFor()
  const profile = await context.newPage()
  await profile.goto('/users/4')
  await profile.getByRole('button', { name: '关注', exact: true }).click()
  await profile.getByRole('button', { name: '已关注' }).waitFor()
  await buttons.first().waitFor({ state: 'detached' })
  await profile.getByRole('button', { name: '更多操作' }).click()
  await profile.getByText('拉黑该用户', { exact: true }).click()
  await profile.getByRole('button', { name: '确认拉黑' }).click()
  await buttons.nth(1).waitFor()
  await profile.getByRole('button', { name: '解除拉黑' }).click()
  await profile.getByRole('button', { name: '关注', exact: true }).waitFor()
  assert.equal(blocked, false)
  assert.equal(following, false)
})

it('私信拉黑后收起输入框，解除后恢复输入', async () => {
  await page.route('**/api/v1/conversations/3/read', route => result(route, { id: 3, peerUserId: 4, peerNickname: '小林' }))
  await page.route('**/api/v1/blocks/check/4', route => result(route, { blocked: false }))
  await page.route('**/api/v1/blocks/4', route => result(route, { blocked: route.request().method() === 'POST' }))
  await page.goto('/workspace/messages/3')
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

it('私信搜索按回车只查一次，更换关键词后立即移除旧候选人', async () => {
  const queries: string[] = []
  await page.route('**/api/v1/users/search?*', route => {
    const keyword = new URL(route.request().url()).searchParams.get('keyword')!
    queries.push(keyword)
    return result(route, { items: [{ userId: 4, nickname: keyword + '同学' }], total: 1 })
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

it('切换私信和通知时分别保留栏宽，通知页按分类检索', async () => {
  await page.route('**/api/v1/notifications?*', route => {
    const query = new URL(route.request().url()).searchParams
    const match = query.get('category') === 'TASK' && query.get('keyword') === '取书'
    const items = match ? [{ id: 1, title: '取书任务已完成', relatedType: 'TASK', relatedId: 7 }] : []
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

it('保存草稿使用当前版本，冲突后保留输入并可另存为新草稿', async () => {
  const saved = { id: 4, draftVersion: 3, title: '帮我打印' }
  let version: string | null = null
  await page.route('**/api/v1/task-drafts/4', route => result(route, saved))
  await page.route('**/api/v1/task-drafts/4?*', route => {
    version = new URL(route.request().url()).searchParams.get('draftVersion')
    return route.fulfill({ status: 409, json: { code: 'RESOURCE_CONFLICT', message: '草稿已更新' } })
  })
  let copy: typeof saved
  await page.route('**/api/v1/task-drafts', route => {
    copy = { ...route.request().postDataJSON(), id: 5, draftVersion: 1 }
    return result(route, copy)
  })
  await page.route('**/api/v1/task-drafts/5', route => result(route, copy))
  await page.goto('/workspace/drafts/4')
  const title = page.getByPlaceholder('任务标题')
  await title.fill('帮我打印三份讲义')
  await page.getByRole('button', { name: '保存草稿' }).click()
  const saveCopy = page.getByRole('button', { name: '另存为新草稿' })
  await saveCopy.waitFor()
  assert.equal(version, '3')
  assert.equal(await title.inputValue(), '帮我打印三份讲义')
  await saveCopy.click()
  await page.waitForURL('**/workspace/drafts/5')
  assert.equal(await title.inputValue(), '帮我打印三份讲义')
})

it('新任务离开时可继续编辑，再选择保存并离开只保存一次', async () => {
  const titles: string[] = []
  await page.route('**/api/v1/task-drafts', route => {
    const body = route.request().postDataJSON()
    titles.push(body.title)
    return result(route, { ...body, id: 9, draftVersion: 1 })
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

it('举报弹窗保护未提交内容，提交期间禁止取消和重复提交', async () => {
  await page.route('**/api/v1/posts/1', route => result(route, { post: { ...post, authorId: 4, authorName: '小林' } }))
  let finish!: () => void
  const submitted = new Promise<void>(resolve => { finish = resolve })
  await page.route('**/api/v1/reports', async route => {
    await submitted
    await result(route, { id: 42 })
  })
  await page.goto('/posts/1')
  const open = page.getByRole('button', { name: '举报', exact: true })
  const dialog = page.getByRole('dialog', { name: '举报帖子' })
  const input = dialog.getByRole('textbox')
  const cancel = dialog.getByRole('button', { name: '取消' })
  const submit = dialog.getByRole('button', { name: '提交举报' })
  await open.click()
  await input.waitFor()
  await page.mouse.click(5, 5)
  await input.fill('测试说明')
  await page.keyboard.press('Escape')
  await page.getByRole('button', { name: '继续填写' }).click()
  assert.equal(await input.inputValue(), '测试说明')
  await cancel.click()
  await page.getByRole('button', { name: '放弃举报' }).click()
  await dialog.waitFor({ state: 'hidden' })

  await open.click()
  assert.equal(await input.inputValue(), '')
  await dialog.getByText('虚假或误导信息').click()
  await input.fill('内容与事实不符')
  const request = page.waitForRequest('**/api/v1/reports')
  await submit.click()
  try {
    assert.deepEqual((await request).postDataJSON(), {
      targetType: 'POST', targetId: 1, reason: '虚假或误导信息', description: '内容与事实不符'
    })
    await page.keyboard.press('Escape')
    assert.equal(await submit.isDisabled(), true)
    assert.equal(await cancel.isDisabled(), true)
  } finally {
    finish()
  }
  await dialog.waitFor({ state: 'hidden' })
})

async function signInAdmin() {
  const accessToken = 'test.' + btoa(JSON.stringify({ sub: '9', sid: 'admin', role: 'ADMIN' })) + '.test'
  await page.route('**/api/v1/auth/refresh', route => result(route, { accessToken }))
  await page.route('**/api/v1/admin/dashboard/todos', route => result(route, []))
}

it('用户封禁只在限时封禁时提交天数，再次打开恢复默认值', async () => {
  await signInAdmin()
  await page.route('**/api/v1/admin/users?*', route => result(route, { items: [{ ...me, enabled: true }], total: 1 }))
  const payloads: unknown[] = []
  await page.route('**/api/v1/admin/users/2/disable', route => {
    payloads.push(route.request().postDataJSON())
    return result(route, null)
  })
  await page.goto('/admin/users')
  const open = page.getByRole('button', { name: '封禁', exact: true })
  const dialog = page.getByRole('dialog', { name: /封禁用户/ })
  await open.click()
  await dialog.getByText('永久封禁', { exact: true }).click()
  await dialog.getByRole('button', { name: '永久封禁该用户' }).click()
  await dialog.waitFor({ state: 'hidden' })
  await open.click()
  await dialog.getByRole('button', { name: '封禁 7 天' }).click()
  await dialog.waitFor({ state: 'hidden' })
  assert.deepEqual(payloads, [{}, { days: 7 }])
})

it('主页分页忽略无效页码，切换栏目后恢复各自页码，窄屏保留翻页入口', async () => {
  await page.route('**/api/v1/users/4/profile', route => result(route, { userId: 4, nickname: '小林' }))
  const reads: string[] = []
  await page.route('**/api/v1/users/4/posts?*', route => {
    const query = new URL(route.request().url()).searchParams
    const current = query.get('page')
    reads.push(`${current}/${query.get('size')}`)
    return result(route, { items: [{ ...post, authorId: 4, title: `第 ${current} 页的帖子` }], total: 12, size: 10 })
  })
  await page.goto('/users/4?page=1.5')
  await page.getByText('第 1 页的帖子').waitFor()
  await page.locator('.el-pager').getByText('2', { exact: true }).click()
  await page.getByText('第 2 页的帖子').waitFor()
  const tabs = page.getByRole('navigation', { name: '主页栏目' })
  await tabs.getByRole('button', { name: '任务' }).click()
  await page.getByText('暂无任务', { exact: true }).waitFor()
  assert.equal(new URL(page.url()).searchParams.get('page'), null)
  assert.equal(await page.locator('.el-pagination').count(), 0)
  await page.setViewportSize({ width: 390, height: 760 })
  await tabs.getByRole('button', { name: '帖子' }).click()
  await page.getByText('第 2 页的帖子').waitFor()
  await page.getByText('2 / 2', { exact: true }).waitFor()
  await page.locator('.el-pagination .btn-prev').click()
  await page.getByText('第 1 页的帖子').waitFor()
  assert.equal(new URL(page.url()).searchParams.get('page'), null)
  assert.deepEqual(reads, ['1/10', '2/10', '2/10', '1/10'])
})

it('从帖子和同学搜索进入同一会话，只有帖子入口带上引用', async () => {
  const conversation = { id: 3, peerUserId: 4, peerNickname: '小林' }
  const requests: unknown[] = []
  await page.route('**/api/v1/conversations', route => {
    requests.push(route.request().postDataJSON())
    return result(route, conversation)
  })
  await page.route('**/api/v1/conversations/3/read', route => result(route, conversation))
  await page.route('**/api/v1/blocks/check/4', route => result(route, { blocked: false }))
  await page.route('**/api/v1/posts/1', route => result(route, { post: { ...post, authorId: 4, authorName: '小林' } }))
  await page.route('**/api/v1/users/search?*', route => result(route, { items: [{ userId: 4, nickname: '小林同学' }], total: 1 }))
  await page.goto('/posts/1')
  await page.getByRole('button', { name: '私信', exact: true }).click()
  const quote = page.getByRole('button', { name: '取消引用' })
  await quote.waitFor()
  assert.deepEqual(Object.fromEntries(new URL(page.url()).searchParams), { contextType: 'POST', contextId: '1' })
  const search = page.getByPlaceholder('搜索同学昵称')
  await search.fill('小林')
  await search.press('Enter')
  await page.getByRole('button', { name: /小林同学/ }).click()
  await page.waitForURL('/workspace/messages/3')
  assert.equal(await search.inputValue(), '')
  assert.equal(await quote.count(), 0)
  assert.deepEqual(requests, [{ peerUserId: 4 }, { peerUserId: 4 }])
})

it('详情页沿用站内来源的主导航，直接打开时归入发现', async () => {
  await page.route('**/api/v1/posts/1', route => result(route, { post }))
  const active = page.getByRole('navigation', { name: '主导航' }).locator('a.is-active')
  for (const [path, label] of [
    ['/', '发现'], ['/workspace/messages/notifications', '消息'], ['/tasks/mine', '我的任务'], ['/users/4', '']
  ]) {
    const referer = new URL(path, server.resolvedUrls!.local[0]).href
    await page.goto('/posts/1', { referer })
    await page.getByRole('heading', { name: post.title, level: 2 }).waitFor()
    assert.deepEqual(await active.allInnerTexts(), label ? [label] : [])
  }
  await page.goto('/posts/1')
  await page.getByRole('heading', { name: post.title, level: 2 }).waitFor()
  assert.deepEqual(await active.allInnerTexts(), ['发现'])
})

it('调整视口时发现页同步切换新标签打开方式和推荐栏', async () => {
  const items = [{ ...post, itemType: 'POST', sourceId: 1 }]
  await page.route('**/api/v1/content?*', route => result(route, { items, total: 1 }))
  await page.route('**/api/v1/home/recommendations', route =>
    result(route, { hotPosts: [{ id: 3, title: '推荐的帖子' }] }))
  await page.goto('/')
  const recommendation = page.getByRole('link', { name: '推荐的帖子' })
  await recommendation.waitFor()
  const link = page.getByRole('link', { name: post.title })
  assert.equal(await link.getAttribute('target'), '_blank')
  await page.setViewportSize({ width: 880, height: 800 })
  await recommendation.waitFor({ state: 'detached' })
  assert.equal(await link.getAttribute('target'), null)
  await page.setViewportSize({ width: 1280, height: 800 })
  await recommendation.waitFor()
  assert.equal(await link.getAttribute('target'), '_blank')
})

it('举报列表只请求当前视图，返回时刷新原页，切换视图后回到第一页', async () => {
  await signInAdmin()
  const queries: string[] = []
  const report = { id: 7, targetType: 'POST', targetId: 10, status: 'PENDING', reason: '重复信息' }
  await page.route('**/api/v1/admin/reports/7', route => result(route, report))
  await page.route('**/api/v1/admin/reports/targets?*', route => {
    const params = new URL(route.request().url()).searchParams
    queries.push(`对象/${params.get('page')}`)
    const group = { targetType: 'POST', targetId: 10, reportCount: 1, latestReportId: 7, targetSummary: '帖子摘要' }
    return result(route, { items: [group], total: 1, size: 20 })
  })
  await page.route('**/api/v1/admin/reports?*', route => {
    const params = new URL(route.request().url()).searchParams
    queries.push(`工单/${params.get('page')}`)
    return result(route, { items: [{ ...report, reason: `工单内容 ${queries.length}` }], total: 23, size: 20 })
  })
  await page.goto('/admin/reports')
  await page.getByText('帖子摘要').waitFor()
  assert.deepEqual(queries, ['对象/1'])
  await page.getByText('全部工单', { exact: true }).click()
  await page.getByText('工单内容 2').waitFor()
  await page.locator('.el-pager').getByText('2', { exact: true }).click()
  await page.getByText('工单内容 3').waitFor()
  await page.getByRole('link', { name: '处理工单' }).click()
  await page.getByRole('heading', { name: '举报工单 #7' }).waitFor()
  await page.goBack()
  await page.getByText('工单内容 4').waitFor()
  await page.setViewportSize({ width: 390, height: 780 })
  await page.getByText('按举报对象', { exact: true }).click()
  await page.getByText('帖子摘要').waitFor()
  assert.deepEqual(queries, ['对象/1', '工单/1', '工单/2', '工单/2', '对象/1'])
})

it('审核状态可用方向键切换，选择全部状态清除查询条件，每次切换只请求一次', async () => {
  await signInAdmin()
  const statuses: (string | null)[] = []
  await page.route('**/api/v1/admin/content-reviews?*', route => {
    const status = new URL(route.request().url()).searchParams.get('status')
    statuses.push(status)
    return result(route, { items: [], total: statuses.length })
  })
  await page.goto('/admin/content-reviews')
  const filter = page.getByRole('radiogroup', { name: '工单状态' })
  const pending = filter.getByRole('radio', { name: '待审核' })
  await pending.focus()
  assert.equal(await pending.isChecked(), true)
  await pending.press('ArrowRight')
  await page.getByText('共 2 条').waitFor()
  assert.equal(await filter.getByRole('radio', { name: '已通过' }).isChecked(), true)
  await filter.getByText('全部状态').click()
  await page.getByText('共 3 条').waitFor()
  assert.equal(await filter.getByRole('radio', { name: '全部状态' }).isChecked(), true)
  await filter.getByText('已驳回').click()
  await page.getByText('共 4 条').waitFor()
  await filter.getByText('已驳回').click()
  await page.getByText('共 5 条').waitFor()
  assert.deepEqual(statuses, ['PENDING', 'APPROVED', null, 'REJECTED', 'REJECTED'])
})

it('运营看板的时间预设与自定义天数保持同步', async () => {
  await signInAdmin()
  await page.route('**/api/v1/admin/dashboard/{task-status,report-status,report-target-type}', route => result(route, []))
  await page.route('**/api/v1/admin/dashboard/trends?*', route => result(route, { days: [] }))
  await page.goto('/admin')
  const presets = page.getByRole('radiogroup', { name: '趋势时间范围' })
  const input = page.getByRole('spinbutton', { name: '自定义天数' })
  await presets.getByRole('radio', { name: '近 7 天' }).press('ArrowRight')
  assert.equal(await input.inputValue(), '14')
  await input.fill('9')
  await input.press('Enter')
  await input.blur()
  assert.equal(await presets.getByRole('radio', { checked: true }).count(), 0)
  await presets.getByText('近 30 天').click()
  assert.equal(await input.inputValue(), '30')
})

it('实名审核只提交确认的关键词，切换状态保留搜索条件，清空后移除关键词', async () => {
  await signInAdmin()
  const endpoint = '**/api/v1/admin/verifications?*'
  const queries: [string | null, string | null, string | null][] = []
  await page.route(endpoint, route => {
    const params = new URL(route.request().url()).searchParams
    queries.push([params.get('keyword'), params.get('status'), params.get('page')])
    return result(route, { items: [], total: 0 })
  })
  await Promise.all([page.waitForResponse(endpoint), page.goto('/admin/verifications')])
  const field = page.getByRole('textbox', { name: '搜索昵称、学校或院系' })
  await field.fill('  小林  ')
  await Promise.all([page.waitForResponse(endpoint), field.press('Enter')])
  await field.fill('未提交')
  const statuses = page.getByRole('radiogroup', { name: '实名状态筛选' })
  await Promise.all([page.waitForResponse(endpoint), statuses.getByText('全部记录').click()])
  await field.hover()
  await Promise.all([page.waitForResponse(endpoint), page.getByRole('search').locator('.el-input__clear').click()])
  assert.deepEqual(queries, [
    [null, 'PENDING', '1'], ['小林', 'PENDING', '1'], ['小林', null, '1'], [null, null, '1']
  ])
})
