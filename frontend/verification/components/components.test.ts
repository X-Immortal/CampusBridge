import assert from 'node:assert/strict'
import { after, before, it } from 'node:test'
import { chromium, type Browser, type Page } from 'playwright'
import { createServer, type ViteDevServer } from 'vite'

let server: ViteDevServer
let browser: Browser

before(async () => {
  server = await createServer({
    server: { host: '127.0.0.1', port: 0, open: false, hmr: false },
    optimizeDeps: { entries: ['verification/components/index.html'] }
  })
  await server.listen()
  browser = await chromium.launch()
})

after(async () => {
  await browser?.close()
  await server?.close()
})

function component(name: string, scenario: string, run: (page: Page) => Promise<void>) {
  it(name + ' ' + scenario, async t => {
    const page = await browser.newPage({ locale: 'zh-CN' })
    t.after(() => page.close())
    page.setDefaultTimeout(10000)
    const errors: Error[] = []
    page.on('pageerror', err => errors.push(err))
    await page.route('**/api/v1/**', route => route.abort())
    await page.goto(new URL('verification/components/index.html#' + name, server.resolvedUrls!.local[0]).href)
    await page.locator('#app[data-v-app]').waitFor()
    await run(page)
    assert.deepEqual(errors, [])
  })
}

component('TaskNotes', '任务取消后接单人看不到私密备注，发布人仍可查看', async page => {
  const note = page.getByText('仅合作双方可见')
  await note.waitFor()
  await page.getByText('取消任务').click()
  assert.equal(await note.count(), 0)
  await page.getByText('公开说明').waitFor()
  await page.getByText('切换为发布人').click()
  await note.waitFor()
})

component('VerificationDetails', '学号默认仅展示末四位，展开再隐藏时移除完整学号', async page => {
  const full = page.getByText('12345678')
  await page.getByText('••••5678').waitFor()
  assert.equal(await full.count(), 0)
  await page.getByLabel('显示完整学号').click()
  await full.waitFor()
  await page.getByLabel('隐藏完整学号').click()
  assert.equal(await full.count(), 0)
})

component('ReviewActions', '取消时清空驳回理由，提交期间锁定编辑和取消操作', async page => {
  const editor = page.getByRole('textbox')
  await page.getByText('驳回', { exact: true }).click()
  await editor.fill('旧理由')
  await page.getByText('取消').click()
  await page.getByText('驳回', { exact: true }).click()
  assert.equal(await editor.inputValue(), '')
  await editor.fill('  补交清晰图片  ')
  await page.getByText('切换提交状态').click()
  assert.ok(await editor.isDisabled())
  assert.ok(await page.getByText('取消').isDisabled())
  await page.getByText('切换提交状态').click()
  await page.getByText('确认驳回').click()
  assert.equal(await page.locator('output').textContent(), '补交清晰图片')
})

component('PostTagInput', '推荐和手动输入共享五个名额，删除后可继续添加', async page => {
  await page.getByText('#图书馆').click()
  const field = page.getByLabel('自定义话题')
  for (const tag of ['学习', '活动', '交流', '自习', '问答']) {
    await field.fill(tag)
    await field.press('Enter')
  }
  await page.getByText('最多添加 5 个话题').waitFor()
  assert.equal(await field.inputValue(), '问答')
  await page.getByLabel('移除话题 图书馆').click()
  await field.press('Enter')
  assert.equal(await page.locator('output').textContent(), '学习,活动,交流,自习,问答')
})

component('PostCommentComposer', '空白内容不可发送，按 Esc 收起后保留草稿', async page => {
  const editor = page.getByLabel('写评论')
  const send = page.getByRole('button', { name: '发表评论' })
  await editor.fill('   ')
  assert.ok(await send.isDisabled())
  await editor.fill('草稿')
  await editor.press('Escape')
  await send.waitFor({ state: 'hidden' })
  await editor.focus()
  assert.equal(await editor.inputValue(), '草稿')
  await send.click()
  assert.equal(await page.locator('output').textContent(), '草稿')
})

component('ImagePicker', '超限和类型错误不改变已选图片，移除后可再次选择', async page => {
  const input = page.locator('input[type=file]')
  const file = (name: string, mimeType = 'image/png') => ({ name, mimeType, buffer: Buffer.from('test') })
  await input.setInputFiles(file('a.png'))
  await page.getByLabel('预览 a.png').waitFor()
  await input.setInputFiles(file('b.png', 'text/plain'))
  await page.getByText('请选择 PNG、JPEG 或 WebP 图片').waitFor()
  await input.setInputFiles([file('b.png'), file('c.png')])
  await page.getByText('最多选择 2 张图片').waitFor()
  assert.equal(await page.locator('output').textContent(), 'a.png')
  await page.getByLabel('移除 a.png').click()
  await page.getByLabel('预览 a.png').waitFor({ state: 'hidden' })
  await input.setInputFiles([file('b.png'), file('c.png')])
  await page.getByLabel('预览 c.png').waitFor()
  assert.equal(await page.locator('output').textContent(), 'b.png,c.png')
})
