import assert from 'node:assert/strict'
import { it } from 'node:test'
import { CanceledError } from 'axios'
import { ApiError } from '@/api/http'
import { useAction, useRequest } from '@/composables/useRequest'

it('切换详情后旧请求的失败不会清除新结果或显示旧的不可见提示', async () => {
  const detail = useRequest<string>()
  let fail!: (reason: Error) => void
  const stale = detail.load(() => new Promise((_, reject) => { fail = reject }))
  await detail.load(async () => '新详情')
  fail(new ApiError('旧详情已删除', 404))
  await stale
  assert.equal(detail.data.value, '新详情')
  assert.equal(detail.error.value, '')
  assert.equal(detail.notFound.value, false)
})

it('重置后不接受迟到的响应，重试时清除上次的资源不可见状态', async () => {
  const detail = useRequest<string>()
  const pending = detail.load(async () => '旧详情')
  detail.reset()
  await pending
  assert.equal(detail.data.value, undefined)
  await detail.load(async () => { throw new ApiError('内容已删除', 410) })
  assert.equal(detail.notFound.value, true)
  assert.equal(detail.errorStatus.value, 410)
  const retry = detail.load(async () => '新详情')
  assert.equal(detail.loading.value, true)
  assert.equal(detail.notFound.value, false)
  assert.equal(detail.errorStatus.value, undefined)
  await retry
  assert.equal(detail.data.value, '新详情')
  assert.equal(detail.loading.value, false)
})

it('同一操作执行期间拒绝重复提交，请求取消后允许重试', async () => {
  const { run, busy } = useAction()
  let cancel!: () => void
  const pending = run(() => new Promise((_, reject) => { cancel = () => reject(new CanceledError()) }))
  let calls = 0
  const send = async () => { calls++ }
  assert.equal(await run(send), false)
  assert.equal(calls, 0)
  assert.equal(busy.value, true)
  cancel()
  assert.equal(await pending, false)
  assert.equal(busy.value, false)
  assert.equal(await run(send), true)
  assert.equal(calls, 1)
})
