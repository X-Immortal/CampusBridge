import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import { browserTest, post, result, siteUrl } from './fixture'

browserTest('混合信息流中，同编号的任务和帖子分别保留任务链接和帖子互动', async page => {
  const items = [
    { itemType: 'TASK', sourceId: uuid(1), status: 'OPEN', title: '帮忙搬桌子', rewardType: 'ONLINE', rewardAmount: 10 },
    { ...post, itemType: 'POST', sourceId: uuid(1), summary: post.content, tags: ['图书馆'] }
  ]
  await page.route('**/api/v1/content?*', route => result(route, { items, total: items.length }))
  await page.route(`**/api/v1/posts/${uuid(1)}/interactions`, route => result(route, { id: uuid(1) }))
  await page.goto('/')
  const task = page.getByRole('article').filter({ hasText: '帮忙搬桌子' })
  const article = page.getByRole('article').filter({ hasText: post.title })
  assert.equal(await task.getByRole('link', { name: '帮忙搬桌子' }).getAttribute('href'), `/tasks/${uuid(1)}`)
  assert.equal(await task.getByRole('button', { name: /点赞|收藏/ }).count(), 0)
  await article.getByRole('button', { name: '点赞，当前 3' }).click()
  await article.getByRole('button', { name: '点赞，当前 4', pressed: true }).waitFor()
  assert.equal(await article.getByRole('link', { name: '查看 0 条评论' }).getAttribute('href'), `/posts/${uuid(1)}#post-replies`)
  await article.getByRole('button', { name: '#图书馆' }).click()
  await page.waitForURL(url => url.searchParams.get('tag') === '图书馆')
})

browserTest('列表未提供互动状态时先查详情，已点赞的帖子执行取消点赞', async page => {
  const item = { ...post, viewerLiked: null, viewerMarked: null }
  const calls: string[] = []
  await page.route('**/api/v1/users/me/posts?*', route => result(route, { items: [item], page: 1, total: 1, size: 12 }))
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => {
    calls.push(route.request().method())
    return result(route, {
      post: item, images: [], pinnedReply: null, pinnedReplyId: null, likedByCurrentUser: true, markedByCurrentUser: false
    })
  })
  await page.route(`**/api/v1/posts/${uuid(1)}/interactions*`, route => {
    calls.push(route.request().method() + new URL(route.request().url()).search)
    return route.fulfill({ status: 204 })
  })
  await page.goto(`/users/${uuid(2)}`)
  await page.getByRole('button', { name: '点赞，当前 3' }).click()
  await page.getByRole('button', { name: '点赞，当前 2', pressed: false }).waitFor()
  assert.deepEqual(calls, ['GET', 'DELETE?type=LIKE'])
})

browserTest('个人主页追加第二页时保留第一页的点赞和收藏', async page => {
  await page.route('**/api/v1/users/me/posts?*', route => {
    const current = Number(new URL(route.request().url()).searchParams.get('page'))
    const items = Array.from({ length: 12 }, (_, i) => ({ ...post, id: uuid((current - 1) * 12 + i + 1) }))
    return result(route, { items, page: current, total: 24, size: 12 })
  })
  await page.route(`**/api/v1/posts/${uuid(1)}/interactions`, route => result(route, { id: uuid(1) }))
  await page.goto(`/users/${uuid(2)}`)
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

browserTest('帖子点赞成功后读取详情遇到临时错误，重试仍保留评论草稿', async page => {
  let reads = 0
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => ++reads === 2
    ? route.fulfill({ status: 500, json: { message: '临时错误', code: 'INTERNAL_ERROR' } })
    : result(route, { post: { ...post, likeCount: reads === 1 ? 3 : 4 }, likedByCurrentUser: reads > 1 }))
  await page.route(`**/api/v1/posts/${uuid(1)}/interactions`, route => result(route, { id: uuid(1) }))
  await page.goto(`/posts/${uuid(1)}`)
  const draft = page.locator('textarea[aria-label="写评论"]')
  await draft.fill('我一般在图书馆三楼')
  await page.getByRole('button', { name: /^点赞/ }).first().click()
  await page.getByText('重新加载', { exact: true }).click()
  await page.locator('[data-tip="取消点赞"]').waitFor()
  assert.equal(await draft.inputValue(), '我一般在图书馆三楼')
})

browserTest('通知定位到楼内回复后，收起再展开仍可继续编辑', async page => {
  const children = [11, 12, 13].map(id => ({ id: uuid(id), rootReplyId: uuid(7), authorId: uuid(3), content: '回复' + id }))
  const root = { id: uuid(7), authorId: uuid(3), content: '三楼', childCount: 3, childPreview: children.slice(0, 2) }
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies?*`, route => result(route, { items: [root], total: 1 }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies/${uuid(13)}/location`, route =>
    result(route, { rootId: uuid(7), rootOffset: 0, childOffset: 2 }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies/${uuid(7)}/children?*`, route => result(route, { items: children, total: 3 }))
  await page.goto(`/posts/${uuid(1)}?reply=${uuid(13)}&compose=1`)
  const draft = page.locator(`#reply-${uuid(13)} textarea`)
  await draft.fill('我也在三楼')
  await page.locator('.thread-actions').getByText('收起').click()
  await page.getByText('展开剩余 1 条回复').click()
  await page.locator(`#reply-${uuid(13)}`).getByRole('button', { name: '回复', exact: true }).click()
  assert.equal(await draft.inputValue(), '我也在三楼')
})

browserTest('刷新时帖子已不可见，不再显示原帖和编辑器', async page => {
  let removed = false
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => removed
    ? route.fulfill({ status: 404, json: { message: '帖子已删除' } })
    : result(route, { post }))
  await page.route(`**/api/v1/posts/${uuid(1)}/interactions`, route => result(route, { id: uuid(1) }))
  await page.goto(`/posts/${uuid(1)}`)
  await page.locator('textarea[aria-label="写评论"]').fill('三楼')
  removed = true
  await page.locator('[data-tip="点赞"]').click()
  await page.getByText('这篇帖子已不可见').waitFor()
  assert.equal(await page.getByText(post.title).count(), 0)
  assert.equal(await page.locator('textarea').count(), 0)
})

browserTest('主页关注后在同一作者的两张卡片同步，拉黑后恢复未关注状态', async page => {
  const context = page.context()
  let following = false
  let blocked = false
  const author = { authorId: uuid(4), authorName: '小林', viewerFollowsAuthor: false }
  const items = [
    { ...author, itemType: 'TASK', sourceId: uuid(7), status: 'OPEN', title: '借一把伞' },
    { ...post, ...author, itemType: 'POST', sourceId: uuid(1) }
  ]
  await context.route('**/api/v1/content?*', route => result(route, { items, total: 2 }))
  await context.route(`**/api/v1/users/${uuid(4)}/profile`, route =>
    result(route, { userId: uuid(4), nickname: '小林', followedByCurrentUser: following }))
  await context.route(`**/api/v1/users/${uuid(4)}/follow`, route => {
    following = route.request().method() === 'POST'
    return result(route, null)
  })
  await context.route(`**/api/v1/blocks/check/${uuid(4)}`, route => result(route, { blocked }))
  await context.route(`**/api/v1/blocks/${uuid(4)}`, route => {
    blocked = route.request().method() === 'POST'
    if (blocked) following = false
    return result(route, { blocked })
  })
  await page.goto('/')
  const buttons = page.getByRole('button', { name: '关注小林' })
  await buttons.nth(1).waitFor()
  const profile = await context.newPage()
  await profile.goto(`/users/${uuid(4)}`)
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

browserTest('举报弹窗保护未提交内容，提交期间禁止取消和重复提交', async page => {
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post: { ...post, authorId: uuid(4), authorName: '小林' } }))
  let finish!: () => void
  const submitted = new Promise<void>(resolve => { finish = resolve })
  await page.route('**/api/v1/reports', async route => {
    await submitted
    await result(route, { id: uuid(42) })
  })
  await page.goto(`/posts/${uuid(1)}`)
  const open = page.getByRole('button', { name: '举报', exact: true })
  const dialog = page.getByRole('dialog', { name: '举报帖子' })
  const input = dialog.getByRole('textbox')
  const cancel = dialog.getByRole('button', { name: '取消' })
  const submit = dialog.getByRole('button', { name: '提交举报' })
  const warnsBeforeLeaving = () => page.evaluate(() =>
    !window.dispatchEvent(new Event('beforeunload', { cancelable: true })))
  await open.click()
  await input.waitFor()
  assert.equal(await warnsBeforeLeaving(), false)
  await page.mouse.click(5, 5)
  await input.fill('测试说明')
  assert.equal(await warnsBeforeLeaving(), true)
  await page.keyboard.press('Escape')
  await page.getByRole('button', { name: '继续填写' }).click()
  assert.equal(await input.inputValue(), '测试说明')
  await cancel.click()
  await page.getByRole('button', { name: '放弃举报' }).click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(await warnsBeforeLeaving(), false)

  await open.click()
  assert.equal(await input.inputValue(), '')
  await dialog.getByText('虚假或误导信息').click()
  await input.fill('内容与事实不符')
  const request = page.waitForRequest('**/api/v1/reports')
  await submit.click()
  try {
    assert.deepEqual((await request).postDataJSON(), {
      targetType: 'POST', targetId: uuid(1), reason: '虚假或误导信息', description: '内容与事实不符'
    })
    await page.keyboard.press('Escape')
    assert.equal(await submit.isDisabled(), true)
    assert.equal(await cancel.isDisabled(), true)
  } finally {
    finish()
  }
  await dialog.waitFor({ state: 'hidden' })
})

browserTest('主页分页忽略无效页码，切换栏目后恢复各自页码，窄屏保留翻页入口', async page => {
  await page.route(`**/api/v1/users/${uuid(4)}/profile`, route => result(route, { userId: uuid(4), nickname: '小林' }))
  const reads: string[] = []
  await page.route(`**/api/v1/users/${uuid(4)}/posts?*`, route => {
    const query = new URL(route.request().url()).searchParams
    const current = query.get('page')
    reads.push(`${current}/${query.get('size')}`)
    return result(route, { items: [{ ...post, authorId: uuid(4), title: `第 ${current} 页的帖子` }], total: 12, size: 10 })
  })
  await page.goto(`/users/${uuid(4)}?page=1.5`)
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

browserTest('个人主页过滤超出接口范围的页码，超出总页数时回到最后一页', async page => {
  await page.route(`**/api/v1/users/${uuid(4)}/profile`, route => result(route, { userId: uuid(4), nickname: '小林' }))
  const reads: number[] = []
  await page.route(`**/api/v1/users/${uuid(4)}/posts?*`, route => {
    const current = Number(new URL(route.request().url()).searchParams.get('page'))
    reads.push(current)
    const items = current > 2 ? [] : [{ ...post, authorId: uuid(4), title: `第 ${current} 页的帖子` }]
    return result(route, { items, total: 12, size: 10, page: current })
  })
  await page.goto(`/users/${uuid(4)}?page=2147483648`)
  await page.getByText('第 1 页的帖子').waitFor()
  await page.goto(`/users/${uuid(4)}?tab=posts&page=3`)
  await page.getByText('第 2 页的帖子').waitFor()
  const params = new URL(page.url()).searchParams
  assert.equal(params.get('page'), '2')
  assert.equal(params.get('tab'), 'posts')
  assert.deepEqual(reads, [1, 3, 2])
})

browserTest('同学搜索和举报记录仅有一页时从失效的页码恢复，并保留筛选', async page => {
  await page.route('**/api/v1/users/search?*', route => {
    const params = new URL(route.request().url()).searchParams
    const items = params.get('page') === '1' ? [{ userId: uuid(4), nickname: '小林' }] : []
    return result(route, { items, total: 1, size: 12 })
  })
  await page.goto('/?q=小林&tab=people&page=2')
  await page.getByLabel('匹配的同学').getByText('小林', { exact: true }).waitFor()
  assert.deepEqual(Object.fromEntries(new URL(page.url()).searchParams), { q: '小林', tab: 'people' })

  await page.route('**/api/v1/reports?*', route => {
    const params = new URL(route.request().url()).searchParams
    const items = params.get('page') === '1' ? [{ id: uuid(1), status: 'PENDING', targetSummary: '测试举报' }] : []
    return result(route, { items, total: 1 })
  })
  await page.goto('/account?tab=reports&status=PENDING&page=2')
  await page.getByText('测试举报', { exact: true }).waitFor()
  assert.deepEqual(Object.fromEntries(new URL(page.url()).searchParams), { tab: 'reports', status: 'PENDING' })
})

browserTest('详情页沿用站内来源的主导航，直接打开时归入发现', async page => {
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post }))
  const active = page.getByRole('navigation', { name: '主导航' }).locator('a.is-active')
  for (const [path, label] of [
    ['/', '发现'], ['/messages?tab=notifications', '消息'], ['/tasks/mine', '我的任务'], [`/users/${uuid(4)}`, '']
  ]) {
    const referer = siteUrl(path)
    await page.goto(`/posts/${uuid(1)}`, { referer })
    await page.getByRole('heading', { name: post.title, level: 2 }).waitFor()
    assert.deepEqual(await active.allInnerTexts(), label ? [label] : [])
  }
  await page.goto(`/posts/${uuid(1)}`)
  await page.getByRole('heading', { name: post.title, level: 2 }).waitFor()
  assert.deepEqual(await active.allInnerTexts(), ['发现'])
})

browserTest('调整视口时发现页同步切换新标签打开方式和推荐栏', async page => {
  const items = [{ ...post, itemType: 'POST', sourceId: uuid(1) }]
  await page.route('**/api/v1/content?*', route => result(route, { items, total: 1 }))
  await page.route('**/api/v1/home/recommendations', route =>
    result(route, { hotPosts: [{ id: uuid(3), title: '推荐的帖子' }] }))
  await page.goto('/')
  const recommendation = page.getByRole('link', { name: '推荐的帖子' })
  await recommendation.waitFor()
  const link = page.getByRole('link', { name: post.title })
  assert.equal(await link.getAttribute('target'), '_blank')
  await page.setViewportSize({ width: 1180, height: 800 })
  await recommendation.waitFor({ state: 'detached' })
  assert.equal(await link.getAttribute('target'), '_blank')
  await page.setViewportSize({ width: 880, height: 800 })
  await link.and(page.locator('a:not([target])')).waitFor()
  await page.setViewportSize({ width: 1280, height: 800 })
  await recommendation.waitFor()
  await link.and(page.locator('a[target="_blank"]')).waitFor()
})

browserTest('取消关注失败保留原状态，重试成功后恢复关注按钮', async page => {
  const writes: string[] = []
  await page.route(`**/api/v1/users/${uuid(4)}/profile`, route => result(route, {
    userId: uuid(4), nickname: '小林', followedByCurrentUser: writes.length < 2
  }))
  await page.route(`**/api/v1/users/${uuid(4)}/follow`, route => {
    writes.push(route.request().method())
    if (writes.length === 1) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '取消关注失败' } })
    return result(route, null)
  })
  await page.goto(`/users/${uuid(4)}`)
  const following = page.getByRole('button', { name: '已关注' })
  await following.click()
  await page.getByText('取消关注失败').waitFor()
  await following.click()
  await page.getByRole('button', { name: '关注', exact: true }).waitFor()
  assert.deepEqual(writes, ['DELETE', 'DELETE'])
})
