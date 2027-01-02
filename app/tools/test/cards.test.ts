import { uuid } from './uuid'
import test from 'node:test'
import assert from 'node:assert/strict'
import { cardData, cardEvent, catalogItem, contentState, controlState, fieldUpdate, nativeTarget, taskBrief } from '../../entry/src/main/ets/agent/cards'
import { readAction } from '../../entry/src/main/ets/agent/projection'

test('草稿卡只读取编号与引用版本，字段及缺项由当前草稿决定', () => {
  const card = cardData('TaskDraftEditor', { draftId: uuid(2), draftVersion: '4',
    fields: { title: '旧标题', routeHint: '私密备注' }, missingRequiredFields: ['unknown'] })
  assert.equal(card.draftId, uuid(2))
  assert.equal(card.draftVersion, 4)
  assert.doesNotMatch(JSON.stringify(card), /旧标题|私密备注|unknown/)
  assert.equal(cardData('TaskDraftEditor', { draftId: -1 }).draftId, undefined)
})

test('卡片和列表沿用发现页字段，只投影公开任务信息', () => {
  const task = { taskId: uuid(1), title: '代取图书', rewardType: 'ONLINE', rewardAmount: 5, status: 'OPEN',
    campus: '仙林', category: 'ERRAND', routeHint: '私密信息', deadline: '2026-12-26T18:00:00' }
  const list = cardData('TaskList', { items: JSON.stringify([task, task, { id: uuid(3), title: '咨询' }, 'invalid']),
    matchReasons: ['同校区'], hasMore: true })
  assert.deepEqual(list.tasks.map(v => v.item.sourceId), [uuid(1), uuid(3)])
  assert.equal(list.tasks[0].reason, '同校区')
  assert.equal(list.tasks[0].item.rewardAmount, 5)
  assert.equal(list.tasks[0].item.category, 'ERRAND')
  assert.ok(!JSON.stringify(list).includes('私密'))
  assert.equal(list.tasks[1].item.matchingMode, undefined)
  assert.equal(taskBrief({ ...task, status: 'COMPLETED' })?.item.deadline, undefined)
  assert.equal(taskBrief({ taskId: -1, title: '无效' }), undefined)
})

test('跳转限定本机业务页面与合法编号，不透传其他命令或私密内容', () => {
  const action = (args: object) => readAction(cardEvent('s', 'button', 'navigateNative', args))
  assert.deepEqual(nativeTarget(action({ page: 'privateChat', userId: uuid(7), url: 'https://example.org' })),
    { page: 'privateChat', userId: uuid(7) })
  assert.deepEqual(nativeTarget(action({ page: 'fulfillmentDetail', taskId: uuid(9), proofId: uuid(30), approve: true })),
    { page: 'fulfillmentDetail', taskId: uuid(9), proofId: uuid(30) })
  for (const args of [{ page: 'userProfile', userId: uuid(1) }, { page: 'taskDetail', taskId: 0 },
    { page: 'privateChat', userId: '1a' }, { page: 'external' }]) {
    assert.equal(nativeTarget(action(args)), undefined)
  }
  const button = (call: string) => catalogItem({ id: 'root', component: 'Button', child: 'label',
    action: { functionCall: { call, args: { page: 'taskDrafts' } } } })
  assert.deepEqual(button('navigateNative')?.action, { event: { name: 'navigateNative', context: { page: 'taskDrafts' } } })
  assert.equal(button('runScript'), undefined)
  assert.equal(catalogItem({ component: 'Web' }), undefined)
  assert.equal(catalogItem({ component: 'RichText' }), undefined)
})

test('卡片保留提醒标题、标签及 Markdown 的数据绑定', () => {
  for (const component of ['AlertBanner', 'Badge', 'Markdown']) {
    const node = catalogItem({ id: 'notice', component, title: '请核对', text: { path: '/text' }, variant: 'warning' })!
    assert.equal(node.component, 'CampusContent')
    assert.deepEqual(node.text, { path: '/text' })
    const content = contentState({ ...node, text: '**请核对交付地点**' })
    assert.equal(content.body, '**请核对交付地点**')
    assert.equal(content.title, component === 'AlertBanner' ? '请核对' : '')
    assert.equal(content.variant, 'warning')
  }
})

test('助手图片仅展示公开帖子和头像，其他图片保留替代说明', () => {
  const image = (url: string) => contentState(catalogItem({ id: 'picture', component: 'Image', url, alt: '配图说明' })!)
  const postImage = `/api/v1/posts/${uuid(10)}/images/${uuid(11)}`
  const avatar = `/api/v1/users/${uuid(12)}/avatar`
  for (const url of [postImage, avatar]) {
    assert.equal(image(url).image, url)
  }
  for (const url of ['https://example.test/photo', 'file:///image', postImage + '?query=1', avatar + '/../me',
    '/api/v1/users/3/avatar', `/api/v1/posts/4/images/${uuid(11)}`, `/api/v1/posts/${uuid(10)}/images/5`,
    `/api/v1/tasks/${uuid(2)}/completion/${uuid(7)}/images/${uuid(3)}`, `/api/v1/disputes/${uuid(3)}/images/${uuid(27)}`]) {
    assert.equal(image(url).image, undefined)
    assert.equal(image(url).body, '配图说明')
  }
})

test('原生表单控件只写入当前卡片绑定的字段，保留布尔值、数值和时间类型', () => {
  for (const [type, value] of [['CheckBox', false], ['Slider', 8], ['DateTimeInput', '2026-12-27T18:00:00']] as const) {
    const input = catalogItem({ id: 'main', component: type, value: { path: '/data/pick' } })
    assert.equal(input?.component, 'CampusField')
    assert.equal(input?.control, type)
    const field = controlState({ ...input, value })
    const patch = JSON.parse(fieldUpdate('r1', field.path, value))
    assert.deepEqual(patch, { version: 'v0.9', updateDataModel: { surfaceId: 'r1', path: '/data/pick', value } })
  }
  assert.equal(controlState({ value: 'false' }).checked, false)
  assert.equal(controlState({ value: true }).checked, true)
  assert.equal(controlState({ value: '0', min: '0', max: 5 }).amount, 0)
  assert.equal(controlState({ min: 1, max: 5, value: '8' }).amount, 5)
  assert.equal(catalogItem({ component: 'CampusField', bindingPath: '/other' }), undefined)
})
