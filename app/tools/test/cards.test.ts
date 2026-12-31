import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { cardEvent, catalogItem, contentState, controlState, fieldUpdate, nativeTarget } from '../../entry/src/main/ets/agent/cards'
import { catalogId, readAction } from '../../entry/src/main/ets/agent/projection'

test('模型只能下发共享目录的基础组件，审批和业务页面由本机管理', () => {
  const source = new URL('../../../agent-service/src/campusbridge_agent/ui/campus_catalog.json', import.meta.url)
  const catalog = JSON.parse(readFileSync(source, 'utf8'))
  assert.equal(catalog.catalogId, catalogId)
  for (const component of Object.keys(catalog.components)) {
    assert.ok(catalogItem({ component, id: 'item', action: { event: { name: 'select' } } }), component)
  }
  for (const component of ['ApprovalConfirmPanel', 'TaskCard', 'TaskDraftEditor', 'Markdown', 'AlertBanner', 'Badge']) {
    assert.equal(catalogItem({ component }), undefined)
  }
})

test('跳转限定本机业务页面与合法编号，不透传其他命令或私密内容', () => {
  const action = (args: object) => readAction(cardEvent('s', 'button', 'navigateNative', args))
  assert.deepEqual(nativeTarget(action({ page: 'privateChat', userId: 7, url: 'https://example.org' })),
    { page: 'privateChat', userId: 7 })
  assert.deepEqual(nativeTarget(action({ page: 'fulfillmentDetail', taskId: 9, proofId: 30, approve: true })),
    { page: 'fulfillmentDetail', taskId: 9, proofId: 30 })
  for (const args of [{ page: 'userProfile', userId: 1 }, { page: 'taskDetail', taskId: 0 },
    { page: 'privateChat', userId: '1a' }, { page: 'external' }]) {
    assert.equal(nativeTarget(action(args)), undefined)
  }
  const button = (call: string) => catalogItem({ id: 'root', component: 'Button', child: 'label',
    action: { functionCall: { call, args: { page: 'taskDrafts' } } } })
  assert.equal(button('navigateNative'), undefined)
  assert.equal(button('runScript'), undefined)
  assert.equal(catalogItem({ component: 'Web' }), undefined)
  assert.equal(catalogItem({ component: 'RichText' }), undefined)
})

test('助手图片仅展示公开帖子和头像，其他图片保留替代说明', () => {
  const image = (url: string) => contentState(catalogItem({ id: 'picture', component: 'Image', url, description: '配图说明' })!)
  for (const url of ['/api/v1/posts/4/images/5', '/api/v1/users/3/avatar']) {
    assert.equal(image(url).image, url)
  }
  for (const url of ['https://example.test/photo', 'file:///image', '/api/v1/posts/4/images/5?query=1',
    '/api/v1/tasks/2/completion/7/images/3', '/api/v1/disputes/3/images/27', '/api/v1/users/2/avatar/../me']) {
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

test('选择器保留显示名与回传值，文本输入保留前后空格', () => {
  const node = catalogItem({ id: 'sites', component: 'ChoicePicker', variant: 'multipleSelection',
    options: [{ label: '仙林', value: 'xl' }], value: { path: '/sites' } })
  const field = controlState({ ...node, value: '["xl"]' })
  assert.deepEqual(field.choices, [{ label: '仙林', value: 'xl' }])
  assert.deepEqual(field.selected, ['xl'])
  assert.equal(controlState({ value: ' 附注 ' }).value, ' 附注 ')
})

test('按共享目录分别启用日期和时间选择器，未指定的另一项默认关闭', () => {
  const time = controlState({ enableTime: true, value: '12:30' })
  assert.equal(time.time, true)
  assert.equal(time.date, false)
  const date = controlState({ enableDate: 'true', value: '2027-01-02' })
  assert.equal(date.time, false)
  assert.equal(date.date, true)
})
