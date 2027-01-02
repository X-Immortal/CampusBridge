import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import type { Page } from 'playwright'
import { reply } from '../fixtures'
import { browserTest, button, formData, image, post, result } from './fixture'

async function menu(page: Page, trigger: string, action: string) {
  await button(page, trigger).click()
  await page.getByRole('menuitem', { name: action, exact: true }).click()
}

browserTest('发帖时校验并合并话题，带图提交后展示待审核状态', async page => {
  const writes: FormData[] = []
  const pending = { ...post, status: 'PENDING_REVIEW' }
  await page.route('**/api/v1/posts', async route => {
    writes.push(await formData(route.request()))
    return result(route, pending)
  })
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post: pending }))
  await page.goto('/posts/new')
  await page.getByPlaceholder('帖子标题').fill('  ' + post.title)
  await page.getByPlaceholder('帖子正文').fill(post.content)
  await page.locator('input[type=file]').setInputFiles({ name: 'desk.png', mimeType: 'image/png', buffer: image })
  await button(page, '话题').click()
  const tag = page.getByLabel('自定义话题')
  await tag.fill('长'.repeat(21))
  await button(page, '添加').click()
  await page.getByText('每个话题最多 20 字').waitFor()
  await tag.fill('#自习')
  await tag.press('Enter')
  await tag.fill('自习')
  await tag.press('Enter')
  await tag.fill('图书馆')
  await button(page.locator('form'), '发布').click()
  await page.getByText('帖子审核中，暂未公开。').waitFor()
  assert.equal(writes.length, 1)
  const data = writes[0].get('data')
  const file = writes[0].get('files')
  assert.ok(data instanceof File && file instanceof File)
  assert.deepEqual(JSON.parse(await data.text()), { title: post.title, content: post.content, tags: ['自习', '图书馆'] })
  assert.deepEqual(Buffer.from(await file.arrayBuffer()), image)
  assert.equal(await page.getByLabel('写评论').count(), 0)
})

browserTest('编辑帖子按调整后的顺序保留原图，保存失败后仍可重试', async page => {
  const images = [11, 12, 13].map(id => ({ id: uuid(id), fileUrl: '/api/v1/images/' + uuid(id) }))
  const writes: unknown[] = []
  await page.route('**/api/v1/images/*', route => route.fulfill({ contentType: 'image/png', body: image }))
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => {
    if (route.request().method() === 'PUT') {
      writes.push(route.request().postDataJSON())
      if (writes.length === 1) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '保存失败' } })
      return result(route, post)
    }
    return result(route, { post, images })
  })
  await page.goto(`/posts/${uuid(1)}/edit`)
  await button(page, '移除图片 2').click()
  await button(page, '前移图片 2').click()
  await page.getByPlaceholder('帖子正文').fill('改到下午')
  await button(page, '保存修改').click()
  await page.getByText('保存失败').waitFor()
  assert.equal(await page.getByPlaceholder('帖子正文').inputValue(), '改到下午')
  await button(page, '保存修改').click()
  await page.waitForURL(`/posts/${uuid(1)}`)
  const body = { title: post.title, content: '改到下午', tags: [], keepFileIds: [uuid(13), uuid(11)] }
  assert.deepEqual(writes, [body, body])
})

browserTest('作者关闭和恢复评论时同步切换输入框，确认删除后返回帖子列表', async page => {
  let status = 'PUBLISHED'
  const writes: string[] = []
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => {
    if (route.request().method() === 'DELETE') writes.push('DELETE')
    return result(route, { post: { ...post, status } })
  })
  await page.route(`**/api/v1/posts/${uuid(1)}/{close,reopen}`, route => {
    const path = new URL(route.request().url()).pathname
    writes.push(route.request().method() + ' ' + path)
    status = path.endsWith('/close') ? 'CLOSED' : 'PUBLISHED'
    return result(route, { ...post, status })
  })
  await page.goto(`/posts/${uuid(1)}`)
  const editor = page.getByLabel('写评论')
  await editor.waitFor()
  await menu(page, '帖子操作', '关闭评论')
  await editor.waitFor({ state: 'hidden' })
  await button(page, '恢复评论').click()
  await editor.waitFor()
  await menu(page, '帖子操作', '删除帖子')
  assert.equal(writes.length, 2)
  await button(page, '确认删除').click()
  await page.waitForURL('/?view=posts')
  assert.deepEqual(writes, [`POST /api/v1/posts/${uuid(1)}/close`, `POST /api/v1/posts/${uuid(1)}/reopen`, 'DELETE'])
})

browserTest('评论与楼内回复分别提交，回复携带父评论编号并定位到新内容', async page => {
  const writes: unknown[] = []
  const root = { id: uuid(7), content: '三楼', authorId: uuid(2), authorName: '小陈' }
  const reply = { id: uuid(8), rootReplyId: uuid(7), parentReplyId: uuid(7), authorId: uuid(2), content: '靠窗的位置' }
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post: { ...post, replyCount: writes.length } }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies`, route => {
    writes.push(route.request().postDataJSON())
    return result(route, writes.length === 1 ? root : reply)
  })
  await page.route(`**/api/v1/posts/${uuid(1)}/replies/*/location`, route =>
    result(route, { rootId: uuid(7), rootOffset: 0, childOffset: writes.length === 2 ? 0 : undefined }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies?*`, route => {
    const children = writes.length === 2 ? [reply] : []
    const items = writes.length ? [{ ...root, childPreview: children, childCount: children.length }] : []
    return result(route, { items, total: items.length })
  })
  await page.goto(`/posts/${uuid(1)}`)
  await page.getByLabel('写评论').fill(' 三楼 ')
  await button(page, '发表评论').click()
  const thread = page.locator(`#reply-${uuid(7)}`)
  await button(thread, '回复').click()
  await page.getByLabel('回复 @小陈').fill(reply.content)
  await button(thread.locator('form'), '回复').click()
  await page.locator(`#reply-${uuid(8)}`).getByText(reply.content).waitFor()
  assert.deepEqual(writes, [{ content: root.content }, { content: reply.content, parentReplyId: uuid(7) }])
  assert.equal(await page.getByLabel('写评论').inputValue(), '')
})

browserTest('作者置顶与取消置顶不重复显示评论，删除本人的评论后移出列表', async page => {
  const root = reply(7)
  let pinned = false
  let removed = false
  const writes: string[] = []
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post, pinnedReply: pinned ? root : undefined }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies?*`, route => result(route, { items: removed ? [] : [root], total: removed ? 0 : 1 }))
  await page.route(`**/api/v1/posts/${uuid(1)}/{replies/${uuid(7)}/pin,pin,replies/${uuid(7)}}`, route => {
    const path = new URL(route.request().url()).pathname.split(`/posts/${uuid(1)}/`)[1]
    writes.push(route.request().method() + ' ' + path)
    pinned = path === `replies/${uuid(7)}/pin`
    removed = path === `replies/${uuid(7)}`
    return result(route, root)
  })
  await page.goto(`/posts/${uuid(1)}`)
  await menu(page, '评论操作', '置顶')
  const badge = page.getByText('作者置顶')
  await badge.waitFor()
  assert.equal(await page.locator(`#reply-${uuid(7)}`).count(), 1)
  await menu(page, '评论操作', '取消置顶')
  await badge.waitFor({ state: 'hidden' })
  await menu(page, '评论操作', '删除')
  await button(page, '确认删除').click()
  await page.locator(`#reply-${uuid(7)}`).waitFor({ state: 'hidden' })
  assert.deepEqual(writes, [`POST replies/${uuid(7)}/pin`, 'DELETE pin', `DELETE replies/${uuid(7)}`])
})

browserTest('评论点赞和取消只更新该条评论，取消帖子收藏使用对应互动类型', async page => {
  const writes: string[] = []
  await page.route(`**/api/v1/posts/${uuid(1)}`, route => result(route, { post, markedByCurrentUser: writes.length < 3 }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies?*`, route =>
    result(route, { items: [{ id: uuid(7), authorId: uuid(3), content: '三楼', likeCount: 1 }], total: 1 }))
  await page.route(`**/api/v1/posts/${uuid(1)}/replies/${uuid(7)}/like`, route => {
    writes.push(route.request().method())
    return result(route, null)
  })
  await page.route(`**/api/v1/posts/${uuid(1)}/interactions?*`, route => {
    writes.push(route.request().method() + new URL(route.request().url()).search)
    return result(route, null)
  })
  await page.goto(`/posts/${uuid(1)}`)
  const thread = page.locator(`#reply-${uuid(7)}`)
  await button(thread, '点赞，当前 1').click()
  await button(thread, '取消点赞，当前 2').click()
  await button(thread, '点赞，当前 1').waitFor()
  await page.locator('[data-tip="取消收藏"]').click()
  await page.locator('[data-tip="收藏"]').waitFor()
  assert.deepEqual(writes, ['POST', 'DELETE', 'DELETE?type=MARK'])
})
