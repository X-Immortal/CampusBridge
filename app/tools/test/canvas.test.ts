import test from 'node:test'
import assert from 'node:assert/strict'
import { Editor, canvasContext, patch, type LocalEdit } from '../../entry/src/main/ets/agent/canvas'
import { catalogId, surfaceChunks } from '../../entry/src/main/ets/agent/projection'
import type { Canvas, CanvasChange } from '../../entry/src/main/ets/agent/assistantApi'
import { compose } from '../../entry/src/main/ets/agent/messages'

const surfaceId = 'draft'
const initial = { fields: { location: '东门', rewardAmount: 10 } }
const version = 'v0.9.1'
function snapshot(revision: number, value: object = initial, open = true): Canvas {
  return { surfaceId, revision, open, operations: [
    { version, createSurface: { surfaceId, catalogId, sendDataModel: true } },
    { version, updateComponents: { surfaceId, components: [
      { id: 'root', component: 'TextField', value: { path: '/fields/location' }, label: '地点' }
    ] } },
    { version, updateDataModel: { surfaceId, path: '', value } }
  ] }
}

function fixture(save?: (change: CanvasChange) => Promise<Canvas>) {
  const changes: CanvasChange[] = []
  let persisted: LocalEdit | undefined
  let fetched = 0
  let refreshed = 0
  const create = (current = snapshot(1)) => new Editor(current, {
    async saveCanvas(thread, id, change) {
      assert.equal(thread, 't')
      assert.equal(id, surfaceId)
      changes.push(change)
      return save ? save(change) : snapshot(change.revision + 1, change.data, change.open)
    },
    async canvas() { fetched++; return snapshot(4, { fields: { location: '西门', rewardAmount: 20 } }) }
  }, 't', {
    read: () => persisted,
    write: (_, value) => { persisted = value }
  }, () => {}, () => { refreshed++ })
  return { create, changes, fetched: () => fetched, refreshed: () => refreshed }
}

test('编辑后重开恢复本机输入，发送前提交完整绑定，收起不关闭，关闭后不附带上下文', async () => {
  const { create, changes } = fixture()
  const first = create()
  first.edit('/fields/location', '北门')
  first.dispose()
  const editor = create()
  const expected = { fields: { location: '北门', rewardAmount: 10 } }
  assert.deepEqual(editor.data, expected)
  assert.equal(JSON.parse(surfaceChunks(editor.id, editor.operations())[1]).updateComponents.components[0].component, 'CampusField')
  await editor.flush()
  assert.deepEqual(changes, [{ revision: 1, data: expected, open: undefined }])
  assert.equal(editor.dirty, false)
  const context = canvasContext([editor])
  assert.deepEqual(compose({ continue: true }, () => 'm', context).forwardedProps, {
    continue: true, canvasRevisions: { draft: 2 }, a2uiClientDataModel: { version, surfaces: { draft: expected } }
  })
  await editor.flush(false)
  assert.deepEqual(canvasContext([editor]), {})
  await editor.flush(true)
  assert.equal(canvasContext([editor]).canvasRevisions?.draft, 4)
})

test('保存期间发生新编辑时按最新版本串行保存，早期响应不能清空后来的输入', async () => {
  const { create, changes } = fixture()
  const editor = create()
  editor.edit('/fields/location', '南门')
  const first = editor.flush()
  editor.edit('/fields/location', '北门')
  await Promise.all([first, editor.flush()])
  assert.deepEqual(changes.map(c => c.revision), [1, 2])
  assert.equal(editor.revision, 3)
  assert.deepEqual(editor.data, { fields: { location: '北门', rewardAmount: 10 } })
  assert.equal(editor.dirty, false)
})

test('修订冲突保留本机更改，用户决定保留时只覆盖自己改过的字段', async () => {
  const { create, fetched } = fixture(async change => {
    if (change.revision === 1) throw { status: 409, code: 'BUSINESS_CONFLICT' }
    return snapshot(5, change.data)
  })
  const editor = create()
  editor.edit('/fields/location', '北门')
  await assert.rejects(editor.flush())
  assert.equal(fetched(), 1)
  assert.equal(editor.conflict, true)
  await assert.rejects(editor.flush(), /核对/)
  assert.deepEqual(editor.data, { fields: { location: '北门', rewardAmount: 20 } })
  editor.resolve(true)
  await editor.flush()
  assert.equal(editor.dirty, false)
  assert.equal(editor.revision, 5)
})

test('保存响应丢失后从新快照核对实际字段，已写入的修改不会再次保存', async () => {
  const { create, changes } = fixture(async () => { throw new Error('响应丢失') })
  const first = create()
  first.edit('/fields/location', '北门')
  await assert.rejects(first.flush())
  first.dispose()
  const saved = snapshot(3, { fields: { location: '北门', rewardAmount: 25 } })
  const reopened = create(saved)
  assert.equal(reopened.dirty, false)
  assert.equal(reopened.conflict, false)
  assert.equal(create(saved).dirty, false)
  await reopened.flush()
  assert.equal(changes.length, 1)
  assert.deepEqual(reopened.data, { fields: { location: '北门', rewardAmount: 25 } })
})

test('新版表单替换了字段结构时可查看本机修改和最新数据，不能覆盖新结构', async () => {
  const { create, changes } = fixture()
  const editor = create()
  editor.edit('/fields/location', '北门')
  editor.restore(snapshot(2, { fields: '新表单' }))
  assert.equal(editor.conflict, true)
  assert.equal(editor.canMerge, false)
  assert.deepEqual(editor.data, { fields: '新表单' })
  assert.match(editor.differences[0], /北门/)
  editor.resolve(true)
  await assert.rejects(editor.flush(), /核对/)
  editor.resolve(false)
  assert.equal(editor.conflict, false)
  assert.equal(editor.dirty, false)
  await editor.flush()
  assert.equal(changes.length, 0)
})

test('其他窗口开始执行或等待答复时重新读取会话，追加上下文与修订号一致，本机修改独立保留', async () => {
  for (const code of ['RUN_ALREADY_ACTIVE', 'INTERRUPT_PENDING']) {
    const { create, refreshed } = fixture(async () => { throw { status: 409, code } })
    const editor = create()
    editor.edit('/fields/location', '北门')
    await assert.rejects(editor.flush())
    assert.equal(refreshed(), 1)
    assert.deepEqual(canvasContext([editor]).a2uiClientDataModel?.surfaces.draft, initial)
    assert.equal(editor.dirty, true)
    editor.dispose()
    assert.deepEqual(create().data, { fields: { location: '北门', rewardAmount: 10 } })
  }
})

test('只应用基准修订匹配的更新，断档查询最新快照，旧事件不回退', async () => {
  const { create, fetched } = fixture()
  const editor = create()
  const event = { surfaceId, revision: 2, baseRevision: 1, open: true,
    a2ui_operations: [{ version, updateDataModel: { surfaceId, path: '/fields/rewardAmount', value: 15 } }] }
  await editor.receive(event)
  assert.deepEqual(editor.data, { fields: { location: '东门', rewardAmount: 15 } })
  await editor.receive({ ...event, baseRevision: 3, revision: 4 })
  await editor.receive(event)
  assert.equal(fetched(), 1)
  assert.equal(editor.revision, 4)
  assert.deepEqual(editor.data, { fields: { location: '西门', rewardAmount: 20 } })
})

test('JSON Pointer 支持转义键、数组和删除，不能改写继承属性', () => {
  const data = { 'a/b': { '~': [1, 2] } }
  assert.deepEqual(patch(data, '/a~1b/~0/0'), { 'a/b': { '~': [null, 2] } })
  assert.deepEqual(patch(data, '/a~1b/~0/0', false), { 'a/b': { '~': [false, 2] } })
  assert.throws(() => patch({}, '/__proto__/unexpected', 1))
  assert.equal('unexpected' in {}, false)
  assert.throws(() => patch(data, '/a~1b/~0/10001', true))
  assert.throws(() => patch(data, '/a~1b/~0/01', true))
})

test('按服务端的列表索引增删字段，后续修改和追加输入使用同一份数据', async () => {
  const editor = fixture().create()
  const changes = [
    { path: '/items', value: ['甲', '乙'] }, { path: '/items/0' }, { path: '/items/3', value: '丙' },
    { path: '/items/1', value: '乙门' }, { path: '/zones/1/location', value: '东门' },
    { path: '/unknown/place' }, { path: '/zones/0/place' }, { path: '/items/10' }, { path: '/fields/rewardAmount' }
  ]
  await editor.receive({ surfaceId, baseRevision: 1, revision: 2, open: true, a2ui_operations: changes.map(change =>
    ({ version, updateDataModel: { surfaceId, ...change } })) })
  assert.deepEqual(canvasContext([editor]).a2uiClientDataModel?.surfaces.draft, {
    fields: { location: '东门' }, items: [null, '乙门', null, '丙'], zones: [null, { location: '东门' }]
  })
  assert.equal(initial.fields.rewardAmount, 10)
  assert.deepEqual(patch(editor.data, ''), {})
  assert.deepEqual(patch(editor.data, '/', initial), initial)
})

test('打开编辑器时回传相同字段不产生无效版本，网络失败后可以继续保存', async () => {
  let online = false
  const { changes, create } = fixture(async change => {
    if (!online) throw new Error('断网')
    return snapshot(2, change.data)
  })
  const editor = create()
  editor.edit('/fields/rewardAmount', 10)
  await editor.flush()
  assert.equal(changes.length, 0)
  editor.edit('/fields/location', '北门')
  await assert.rejects(editor.flush())
  assert.equal(editor.dirty, true)
  online = true
  await editor.flush()
  assert.equal(editor.dirty, false)
  assert.equal(changes.length, 2)
})

test('本机编辑记录损坏不阻断会话，已保存的 Canvas 仍可查看与重新编辑', async () => {
  const editor = new Editor(snapshot(3), {
    async canvas() { return snapshot(3) },
    async saveCanvas(_, _id, change) { return snapshot(4, change.data) }
  }, 't', {
    read() { throw new Error('本机文件损坏') },
    write() {}
  }, () => {})
  assert.match(editor.error, /本机/)
  assert.deepEqual(editor.data, initial)
  editor.edit('/fields/rewardAmount', 20)
  await editor.flush()
  assert.equal(editor.error, '')
  assert.equal(editor.revision, 4)
})
