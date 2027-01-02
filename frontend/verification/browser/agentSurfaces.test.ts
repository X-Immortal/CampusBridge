import assert from 'node:assert/strict'
import { once } from 'node:events'
import { createServer, type ServerResponse } from 'node:http'
import type { AgentSchema } from '@/api/agent'
import { canvasState, catalog, detail, message, respond, setup, stream, threadId, url } from './agentFixture'
import { browserTest, button, image } from './fixture'

browserTest('界面随独立段落出现，后续分片保留输入，跨页恢复按正文顺序展示', async page => {
  function field(surfaceId: string): AgentSchema<'SurfaceSnapshot'> {
    return { surfaceId, operations: [
      { version: 'v0.9.1', createSurface: { surfaceId, catalogId: catalog.catalogId, sendDataModel: false } },
      { version: 'v0.9.1', updateComponents: { surfaceId, components: [
        { id: 'root', component: 'TextField', label: '地点', value: { path: '/place' } }
      ] } },
      { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value: { place: surfaceId } } }
    ] }
  }
  const snapshots = ['second', 'first', 'unused'].map(field)
  const state = detail()
  await setup(page, state)
  const messageId = 'mixed'
  let output: ServerResponse
  let runId = ''
  let content = ''
  const frame = (event: object) => 'data: ' + JSON.stringify(event) + '\n\n'
  function append(delta: string) {
    content += delta
    output.write(frame({ type: 'TEXT_MESSAGE_CONTENT', messageId, delta }))
  }
  const server = createServer(async (request, response) => {
    let body = ''
    for await (const chunk of request) body += chunk
    runId = JSON.parse(body).runId
    output = response
    response.writeHead(200, { 'Content-Type': 'text/event-stream', 'Access-Control-Allow-Origin': '*' })
    response.write(frame({ type: 'RUN_STARTED', threadId, runId }))
    for (const { surfaceId, operations } of snapshots) {
      response.write(frame({ type: 'ACTIVITY_SNAPSHOT', activityType: 'a2ui-surface', messageId: surfaceId,
        content: { presentation: 'inline', surfaceId, a2ui_operations: operations } }))
    }
    response.write(frame({ type: 'TEXT_MESSAGE_START', role: 'assistant', messageId }))
    append('先选起点。\n\n[起点](cb://surface/first')
  })
  server.listen(0, '127.0.0.1')
  try {
    await once(server, 'listening')
    const address = server.address()
    assert.ok(address && typeof address === 'object')
    await page.route(stream, route => route.continue({ url: 'http://127.0.0.1:' + address.port + '/stream' }))
    await page.goto(url)
    await message(page).fill('选地点')
    await button(page, '发送').click()
    const fields = page.locator('.assistant a2ui-surface input')
    await page.locator('.assistant').getByText('起点', { exact: true }).waitFor()
    assert.equal(await page.locator('a2ui-surface').count(), 0)
    append(')\n\n再选终点。')
    await fields.first().fill('北门')
    assert.notEqual(await page.locator('a2ui-surface').evaluate(el => getComputedStyle(el).animationName), 'none')
    append('\n\n[终点](cb://surface/second)\n\n确认后出发。\n\n[无此界面](cb://surface/missing)')
    await fields.nth(1).waitFor()
    output!.end(frame({ type: 'TEXT_MESSAGE_END', messageId }) + frame({ type: 'RUN_FINISHED', threadId, runId }))
    state.timeline = [{ kind: 'message', role: 'assistant', itemId: 'message:mixed', content }]
    state.referencedSurfaces = snapshots.slice(0, 2)
    for (const reload of [false, true]) {
      if (reload) await page.reload()
      await page.locator('.assistant').getByText('无此界面', { exact: true }).waitFor()
      assert.equal(await fields.count(), 2)
      assert.equal(await fields.first().inputValue(), reload ? 'first' : '北门')
      assert.equal(await fields.nth(1).inputValue(), 'second')
      if (reload) assert.equal(await page.locator('a2ui-surface').first().evaluate(el => getComputedStyle(el).animationName), 'none')
      const order = await page.locator('.assistant .paragraph-node, .assistant a2ui-surface').evaluateAll(nodes =>
        nodes.map(node => node.matches('a2ui-surface') ? '表单' : node.textContent))
      assert.deepEqual(order, ['先选起点。', '表单', '再选终点。', '表单', '确认后出发。', '无此界面'])
    }
  } finally {
    server.closeAllConnections()
    server.close()
  }
})

browserTest('代码、句中链接和用户消息不挂载内嵌界面', async page => {
  const link = '[地点](cb://surface/place)'
  const operations: AgentSchema<'SurfaceSnapshot'>['operations'] = [
    { version: 'v0.9.1', createSurface: { surfaceId: 'place', catalogId: catalog.catalogId, sendDataModel: false } },
    { version: 'v0.9.1', updateComponents: { surfaceId: 'place', components: [{ component: 'Text', id: 'root', text: '北门' }] } }
  ]
  await setup(page, detail({ referencedSurfaces: [{ surfaceId: 'place', operations }], timeline: [
    { kind: 'message', itemId: 'message:user', role: 'user', content: link },
    { kind: 'message', itemId: 'message:assistant', role: 'assistant', content: '这里是' + link + '。\n\n`' + link + '`' }
  ] }))
  await page.goto(url)
  await page.locator('.assistant code').filter({ hasText: link }).waitFor()
  assert.equal(await page.locator('a2ui-surface').count(), 0)
  assert.equal(await page.locator('.assistant a').count(), 0)
})

browserTest('编辑区随栏宽排列字段，多行输入随文字和可用宽度调整高度', async page => {
  const surfaceId = 'delivery'
  const description = '在图书馆取件，送达南门后联系我。'.repeat(10)
  const components = [
    { id: 'root', component: 'Column', children: ['places', 'description'] },
    { id: 'places', component: 'Row', children: ['from', 'to'] },
    { id: 'description', component: 'TextField', variant: 'longText', label: '任务说明', value: { path: '/description' } },
    { id: 'from', component: 'TextField', label: '取件地点', value: { path: '/from' } },
    { id: 'to', component: 'TextField', label: '送达地点', value: { path: '/to' } }
  ]
  const state = detail(canvasState({ surfaceId, title: '送件安排', summary: '填写取件和送达地点。', revision: 1, open: true, operations: [
    { version: 'v0.9.1', createSurface: { surfaceId, catalogId: catalog.catalogId, sendDataModel: true } },
    { version: 'v0.9.1', updateComponents: { surfaceId, components } },
    { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value: { from: '图书馆', to: '', description } } }
  ] }))
  await setup(page, state)
  await page.goto(url)
  const handle = page.getByRole('separator', { name: '调整编辑区宽度' })
  const surface = page.locator('.canvas a2ui-surface')
  const fields = surface.locator('input')
  const positions = () => fields.evaluateAll(inputs => inputs.map(el => el.getBoundingClientRect().top))
  await handle.press('Home')
  await fields.last().waitFor()
  const notes = surface.locator('textarea')
  const height = () => notes.evaluate(el => {
    if (el.scrollHeight > el.clientHeight + 1) throw new Error('任务说明未完整显示')
    return el.clientHeight
  })
  const narrow = await height()
  const [first, second] = await positions()
  assert.ok(first < second)
  assert.ok(await surface.evaluate(el => el.scrollWidth <= el.clientWidth))
  await fields.last().fill('南门')
  await handle.press('End')
  const [left, right] = await positions()
  assert.equal(left, right)
  assert.equal(await fields.last().inputValue(), '南门')
  const wide = await height()
  assert.ok(wide < narrow)
  await notes.fill('简短说明')
  assert.ok(await height() < wide)
  await notes.fill(description + '\n' + description)
  assert.ok(await height() > wide)
})

function formThread(surfaceId: string, components: AgentSchema<'JsonObject'>[], value: AgentSchema<'JsonObject'> = {}) {
  return detail({ referencedSurfaces: [{ surfaceId, operations: [
    { version: 'v0.9.1', createSurface: { surfaceId, catalogId: catalog.catalogId, sendDataModel: false } },
    { version: 'v0.9.1', updateComponents: { surfaceId, components } },
    { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value } }
  ] }], timeline: [{ kind: 'message', role: 'assistant', itemId: 'message:form', content: '[填写表单](cb://surface/' + surfaceId + ')' }] })
}

browserTest('确认卡保留正文换行，操作随宽度换行，提交气泡标出所选按钮', async page => {
  const surfaceId = 'review'
  const context = { draftId: 17, draftVersion: 1 }
  const components = [
    { id: 'root', component: 'Column', children: ['summary', 'publish', 'cancel'] },
    { id: 'summary', component: 'Text', text: '**决赛摄影**\n仙林校区' },
    { id: 'publish', component: 'Button', child: 'yes', action: { event: { name: 'publish', context } } },
    { id: 'yes', component: 'Text', text: '确认提交并发起发布审批' },
    { id: 'cancel', component: 'Button', child: 'no', action: { event: { name: 'cancel', context } } },
    { id: 'no', component: 'Text', text: '暂不提交，继续修改' }
  ]
  await setup(page, formThread(surfaceId, components))
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const surface = page.locator('a2ui-surface')
  const buttons = surface.locator('button')
  const positions = () => buttons.evaluateAll(items => items.map(item => item.getBoundingClientRect().top))
  await buttons.last().waitFor()
  assert.equal(await surface.locator('p').first().innerText(), '决赛摄影\n仙林校区')
  const [left, right] = await positions()
  assert.equal(left, right)
  await page.setViewportSize({ width: 360, height: 800 })
  const [first, second] = await positions()
  assert.ok(first < second)
  assert.ok(await surface.evaluate(el => el.scrollWidth <= el.clientWidth))
  await buttons.last().click()
  const reply = page.locator('article.user .bubble')
  assert.equal(await reply.textContent(), '暂不提交，继续修改')
})

browserTest('选项随可用宽度排列，单一提交操作只回显字段和所选文案', async page => {
  const surfaceId = 'terms'
  const budget = { path: '/budget' }
  const delivery = { path: '/delivery' }
  const components = [
    { id: 'root', component: 'Column', children: ['amount', 'time', 'send'] },
    { id: 'amount', component: 'ChoicePicker', displayStyle: 'chips', label: '预算（元）', value: budget,
      options: [{ label: '28元（参考原单）', value: '28' }, { label: '35元', value: '35' }, { label: '50元', value: '50' }] },
    { id: 'time', component: 'ChoicePicker', displayStyle: 'chips', label: '交付时间（照片电子版）', value: delivery,
      options: [{ label: '1月6日 22:00前', value: 'early' }, { label: '1月7日 12:00前', value: 'late' }] },
    { id: 'send', component: 'Button', variant: 'primary', child: 'label', action: { event: { name: 'choose', context: { budget, delivery, draftId: { path: '/draftId' }, draftVersion: 1 } } } },
    { id: 'label', component: 'Text', text: '确认选择' }
  ]
  await setup(page, formThread(surfaceId, components, { budget: [], delivery: [], draftId: 17 }))
  await page.route(stream, route => respond(route))
  await page.goto(url)
  const surface = page.locator('a2ui-surface')
  const label = surface.getByText('预算（元）')
  const price = button(surface, '35元')
  await price.click()
  const top = () => price.evaluate(el => el.getBoundingClientRect().top)
  const bottom = () => label.evaluate(el => el.getBoundingClientRect().bottom)
  assert.ok(await top() < await bottom())
  await page.setViewportSize({ width: 320, height: 820 })
  assert.ok(await top() > await bottom())
  assert.equal(await price.getAttribute('aria-pressed'), 'true')
  assert.ok(await surface.evaluate(el => el.scrollWidth <= el.clientWidth))
  await button(surface, '1月7日 12:00前').click()
  await button(surface, '确认选择').click()
  const reply = page.locator('article.user .bubble')
  await reply.waitFor()
  assert.deepEqual(await reply.locator('dd').allTextContents(), ['35元', '1月7日 12:00前'])
  assert.doesNotMatch(await reply.textContent() ?? '', /确认选择|draft|草稿|17/)
  assert.ok(await reply.evaluate(el => el.scrollWidth <= el.clientWidth))
})

browserTest('共享目录所有控件都能渲染，提交后显示选择文案并保留原始快照', async page => {
  const surfaceId = 'fields'
  const context = Object.fromEntries(['location', 'flag', 'time', 'day', 'amount'].map(key => [key, { path: '/' + key }]))
  const components = [
    { id: 'root', component: 'Column', children: ['row', 'pic', 'line', 'tabs', 'list', 'place', 'flag', 'time', 'day', 'amount', 'send'] },
    { id: 'row', component: 'Row', children: ['icon', 'title'] },
    { id: 'icon', component: 'Icon', name: 'locationOn' },
    { id: 'title', component: 'Text', text: '**仙林校区**' },
    { id: 'pic', component: 'Image', url: 'https://example.invalid/map.png', description: '地图', variant: 'icon' },
    { id: 'line', component: 'Divider' },
    { id: 'tabs', component: 'Tabs', tabs: [{ title: '要求', child: 'card' }, { title: '说明', child: 'caption' }] },
    { id: 'card', component: 'Card', child: 'note' },
    { id: 'note', component: 'Text', text: '取件说明' },
    { id: 'caption', component: 'Text', text: '补充说明' },
    { id: 'list', component: 'List', children: { componentId: 'entry', path: '/items' } },
    { id: 'entry', component: 'Text', text: { path: 'name' } },
    { id: 'place', component: 'TextField', label: '送达地点', value: context.location },
    { id: 'flag', component: 'CheckBox', label: '轻拿轻放', value: context.flag },
    { id: 'time', component: 'ChoicePicker', label: '时间', options: [{ value: 'am', label: '上午' }, { value: 'pm', label: '下午' }], value: context.time },
    { id: 'day', component: 'DateTimeInput', enableDate: true, label: '日期', value: context.day },
    { id: 'amount', component: 'Slider', label: '报酬', min: 0, max: 50, value: context.amount },
    { id: 'send', component: 'Button', variant: 'primary', child: 'label', action: { event: { name: 'submit', context } } },
    { id: 'label', component: 'Text', text: '提交选择' }
  ]
  assert.deepEqual(new Set(components.map(c => c.component)), new Set(Object.keys(catalog.components)))
  const value = { location: '北门', flag: false, time: ['am'], day: '2027-01-02', amount: 15, items: [{ name: '包裹一' }, { name: '包裹二' }] }
  const state = formThread(surfaceId, components, value)
  await setup(page, state)
  await page.route('https://example.invalid/map.png', route => route.fulfill({ contentType: 'image/png', body: image }))
  let payload: AgentSchema<'UserAction'> | undefined
  await page.route(stream, route => {
    payload = route.request().postDataJSON().forwardedProps.userAction
    state.timeline.push({ kind: 'form_reply', role: 'user', itemId: 'form_reply:1', payload })
    return respond(route)
  })
  await page.setViewportSize({ width: 375, height: 812 })
  await page.goto(url)
  const surface = page.locator('a2ui-surface')
  await surface.getByText('仙林校区', { exact: true }).waitFor()
  await surface.getByText('取件说明').waitFor()
  await surface.getByText('说明', { exact: true }).click()
  await surface.getByText('补充说明').waitFor()
  await surface.getByText('包裹二').waitFor()
  assert.ok(await surface.evaluate(el => el.scrollWidth <= el.clientWidth))
  const place = surface.locator('input[type=text]')
  await place.fill('西门')
  await surface.getByText('轻拿轻放').click()
  await surface.getByText('下午').click()
  await surface.locator('input[type=date]').fill('2027-01-05')
  await surface.locator('input[type=range]').press('ArrowRight')
  await surface.getByText('提交选择').click()
  await page.locator('article.user').getByText('下午').waitFor()
  assert.equal(payload?.sourceComponentId, 'send')
  assert.deepEqual(payload?.context, { location: '西门', flag: true, time: ['pm'], day: '2027-01-05', amount: 16 })
  await page.reload()
  await page.locator('article.user').getByText('西门').waitFor()
  assert.equal(await page.locator('article.user').getByText('提交选择').count(), 0)
  assert.equal(await place.inputValue(), '北门')
  assert.ok(await surface.evaluate(el => (el as HTMLElement).inert))
})
