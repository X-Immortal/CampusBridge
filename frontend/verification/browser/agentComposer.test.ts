import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import { browserTest, button, image, imageTransfer, pasteImage } from './fixture'
import { detail, message, respond, setup, stream, url } from './agentFixture'

browserTest('已发送图片在气泡上方，悬停可复制文字和引用名称', async page => {
  const picture = { type: 'image', source: { type: 'data', mimeType: 'image/png', value: image.toString('base64') } } as const
  const text = `看看[代取包裹](cb://task/${uuid(101)}?version=3)`
  await setup(page, detail({ timeline: [
    { kind: 'message', role: 'user', itemId: 'pic', content: [picture] },
    { kind: 'message', role: 'user', itemId: 'mixed', content: [{ type: 'text', text }, picture, picture] }
  ] }))
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write'])
  await page.goto(url)
  const rows = page.locator('article.user')
  await rows.last().waitFor()
  assert.equal(await rows.first().locator('.bubble').count(), 0)
  const row = rows.last()
  const photos = row.getByAltText('对话图片')
  const bubble = (await row.locator('.bubble').boundingBox())!
  const photo = (await photos.last().boundingBox())!
  assert.equal(await photos.count(), 2)
  assert.ok(photo.y + photo.height < bubble.y)
  assert.ok(Math.abs(photo.x + photo.width - bubble.x - bubble.width) < 1)
  assert.equal(photo.width, photo.height)
  await row.hover()
  await button(row, '复制文字').click()
  await button(row, '已复制').waitFor()
  assert.equal(await page.locator('.el-message').count(), 0)
  assert.equal(await page.evaluate(() => navigator.clipboard.readText()), '看看代取包裹')
})

browserTest('服务端明确拒收后移除回显并恢复图文和原引用', async page => {
  const state = detail()
  await setup(page, state)
  await page.route(stream, route => route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '图片不符合要求' } }))
  await page.goto(url + '?draft=' + uuid(5) + '&version=3')
  await button(page, '移除任务草稿').waitFor()
  await page.locator('.composer .entry.expanded').waitFor()
  assert.equal(await message(page).getAttribute('placeholder'), '输入你的问题…')
  await button(page, '添加内容').click()
  const chooser = page.waitForEvent('filechooser')
  await page.getByRole('menuitem', { name: '添加图片' }).click()
  await (await chooser).setFiles({ name: 'photo.png', mimeType: 'image/png', buffer: image })
  await message(page).press('Control+End')
  await page.keyboard.insertText('  看看这张图  ')
  await button(page, '发送').click()
  await page.getByText('图片不符合要求').waitFor()
  assert.equal(await page.locator('article.user').count(), 0)
  assert.equal(await message(page).textContent(), '任务草稿  看看这张图  ')
  await button(page, '移除图片 1').waitFor()
  await button(page, '移除任务草稿').waitFor()
})

browserTest('输入框按可用宽度展开，长文在框内滚动，删短后恢复单行', async page => {
  await setup(page, detail())
  await page.goto(url)
  const input = message(page)
  const entry = page.locator('.composer .entry')
  await input.fill('下午能送到吗？')
  const height = (await entry.boundingBox())!.height
  const mode = button(page, '操作确认方式，逐项确认')
  const compact = (await mode.boundingBox())!
  const edit = (await input.boundingBox())!
  assert.ok(edit.x + edit.width <= compact.x)
  assert.ok(compact.x + compact.width <= (await button(page, '发送').boundingBox())!.x)
  await input.press('Shift+Enter')
  await page.locator('.entry.expanded').waitFor()
  await page.keyboard.insertText('送到南门。')
  assert.equal(await input.evaluate(el => getComputedStyle(el, '::before').content), 'none')
  assert.ok((await entry.boundingBox())!.height > height)
  assert.equal((await mode.boundingBox())!.x, compact.x)
  assert.equal((await mode.boundingBox())!.y, (await button(page, '发送').boundingBox())!.y)
  await input.fill('帮我查一下仙林校区的任务，尽量选下午三点之前能送到的。')
  await page.locator('.entry:not(.expanded)').waitFor()
  await page.setViewportSize({ width: 375, height: 812 })
  await page.locator('.entry.expanded').waitFor()
  await input.fill('校园互助'.repeat(150))
  await page.waitForFunction(() => {
    const el = document.querySelector('.composer .tiptap')!
    return el.scrollHeight > el.clientHeight && el.clientHeight > 100
  })
  const layout = await input.evaluate(el => {
    el.scrollTop = el.scrollHeight
    return { height: el.clientHeight, top: el.scrollTop, line: parseFloat(getComputedStyle(el).lineHeight) }
  })
  assert.ok(layout.top > 0 && layout.height <= layout.line * 6 + 1)
  assert.ok((await button(page, '发送').boundingBox())!.y > (await input.boundingBox())!.y + layout.height)
  await input.fill('好的')
  await page.locator('.entry:not(.expanded)').waitFor()
  assert.equal((await entry.boundingBox())!.height, height)
  assert.equal((await entry.locator('.measure').boundingBox())!.width, (await input.boundingBox())!.width)
})

browserTest('粘贴图片和文字换行共用展开布局，清空附件后恢复单行', async page => {
  await setup(page, detail())
  await page.goto(url)
  const input = message(page)
  const composer = page.locator('.composer')
  const field = async () => input.evaluate(el => {
    const rect = el.getBoundingClientRect()
    const button = el.closest('form')!.querySelector('.send')!.getBoundingClientRect()
    return { width: rect.width, height: rect.height, gap: button.top - rect.bottom }
  })
  await input.focus()
  const compact = await field()
  await input.press('Shift+Enter')
  await composer.locator('.expanded').waitFor()
  const expanded = await field()
  assert.ok(expanded.height >= compact.height * 2 - 1)
  await input.fill('')
  await composer.locator('.entry:not(.expanded)').waitFor()
  await pasteImage(input)
  await composer.getByAltText('待发送图片').waitFor()
  assert.deepEqual(await field(), expanded)
  assert.equal(await input.getAttribute('placeholder'), '输入你的问题…')
  assert.equal(await input.evaluate(el => document.activeElement === el), true)
  assert.equal(await button(page, '发送').isEnabled(), true)
  await page.keyboard.type('hi')
  await button(page, '移除图片 1').click()
  await composer.locator('.entry:not(.expanded)').waitFor()
  assert.equal(await input.textContent(), 'hi')
  assert.equal(await input.evaluate(el => document.activeElement === el), true)
  assert.deepEqual(await field(), compact)
})

browserTest('会话区拖入图片后在正文上方排序和剪贴，发送时保留正文与图片顺序', async page => {
  await setup(page, detail())
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const input = message(page)
  await input.fill('这两张图有什么区别？')
  const dataTransfer = await imageTransfer(page, image, await input.screenshot())
  const area = page.locator('.conversation')
  await area.dispatchEvent('dragenter', { dataTransfer })
  const prompt = page.getByText('松开添加图片')
  await prompt.waitFor()
  await area.dispatchEvent('drop', { dataTransfer })
  await prompt.waitFor({ state: 'hidden' })
  const photos = page.getByAltText('待发送图片')
  await photos.nth(1).waitFor()
  assert.equal(await input.locator('img[alt="待发送图片"]').count(), 0)
  const sources = () => photos.evaluateAll(items => items.map(el => el.getAttribute('src')))
  const [a, b] = await sources()
  const first = button(page, '图片 1')
  await first.dragTo(button(page, '图片 2'))
  assert.deepEqual(await sources(), [b, a])
  await first.click()
  await page.keyboard.press('Control+x')
  assert.deepEqual(await sources(), [a])
  await page.keyboard.press('Control+v')
  assert.deepEqual(await sources(), [a, b])
  await first.dragTo(button(page, '图片 2'))
  const request = page.waitForRequest(stream)
  await button(page, '发送').click()
  const { content } = (await request).postDataJSON().messages[0]
  assert.deepEqual(content[0], { type: 'text', text: '这两张图有什么区别？' })
  assert.deepEqual(content.slice(1).map((part: { source: { value: string } }) => 'data:image/png;base64,' + part.source.value), [b, a])
})

browserTest('助手连续粘贴时等待图片读完并按粘贴顺序发送', async page => {
  await setup(page, detail())
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const input = message(page)
  await input.fill('对比一下')
  const second = await input.screenshot()
  await page.evaluate(() => {
    const read = FileReader.prototype.readAsDataURL
    FileReader.prototype.readAsDataURL = function (file) {
      FileReader.prototype.readAsDataURL = read
      window.addEventListener('release-read', () => read.call(this, file), { once: true })
    }
  })
  await pasteImage(input)
  await pasteImage(input, second)
  assert.ok(await button(page, '发送').isDisabled())
  await page.evaluate(() => window.dispatchEvent(new Event('release-read')))
  const request = page.waitForRequest(stream)
  await button(page, '发送').click()
  const { content } = (await request).postDataJSON().messages[0]
  assert.deepEqual(content.slice(1).map((part: { source: { value: string } }) => part.source.value),
    [image.toString('base64'), second.toString('base64')])
})

browserTest('等待接收时可以续写，拒收后保留原消息和新草稿', async page => {
  await setup(page, detail())
  let reject!: () => void
  const gate = new Promise<void>(resolve => { reject = resolve })
  let sends = 0
  await page.route(stream, async route => {
    sends++
    await gate
    await route.fulfill({ status: 400, json: { code: 'VALIDATION_FAILED', message: '消息未被接收' } })
  })
  await page.goto(url)
  await message(page).fill('原来的要求')
  await Promise.all([page.waitForRequest('**/runs/stream'), button(page, '发送').click()])
  await page.keyboard.insertText('后来补充的要求')
  assert.ok(await button(page, '发送').isDisabled())
  await page.keyboard.press('Enter')
  assert.equal(await message(page).textContent(), '后来补充的要求')
  reject()
  await page.getByText('消息未被接收').waitFor()
  assert.equal(await message(page).innerText(), '原来的要求\n后来补充的要求')
  assert.equal(sends, 1)
})
