import test from 'node:test'
import assert from 'node:assert/strict'
import type { AxiosInstance, AxiosRequestConfig } from '@ohos/axios'
import { AssistantApi } from '../../entry/src/main/ets/agent/assistantApi'

function client(body: unknown = { code: 'SUCCESS', data: null }) {
  const requests: AxiosRequestConfig[] = []
  const api = new AssistantApi({
    async request(request: AxiosRequestConfig) {
      requests.push(JSON.parse(JSON.stringify(request)))
      return { data: body }
    }
  } as AxiosInstance)
  return { requests, api }
}

test('原生页发起会话只发送业务引用，历史游标原样传给分页接口', async () => {
  const { api, requests } = client()
  const task = { taskId: 9, title: '  归还图书  ', termsVersion: 2, proofId: 4,
    routeHint: '仅履约双方可见', imageUrls: ['private.jpg'] }
  await api.create(task)
  await api.create({ draftId: 3, draftVersion: 7 })
  await api.create()
  await api.threads(3)
  const cursor = '2026-12-23T00:01:23+00:00|message:1'
  await api.thread('th/3', cursor)
  assert.deepEqual(requests[0], { method: 'POST', url: '/api/agent/v1/threads',
    data: { taskId: 9, title: '归还图书', termsVersion: 2, proofId: 4 } })
  assert.deepEqual(requests[1].data, { draftId: 3, draftVersion: 7 })
  assert.deepEqual(requests[2].data, {})
  assert.deepEqual(requests[3].params, { page: 3, size: 20 })
  assert.deepEqual(requests[4], { method: 'GET', url: '/api/agent/v1/threads/th%2F3',
    params: { before: cursor, limit: 30 } })
})

test('停止仅取消当前轮次，删除会话与删除单条记忆使用各自的资源路径', async () => {
  const { api, requests } = client()
  await api.cancel('a/b', 'c/d')
  await api.archive('a/b')
  await api.memories()
  await api.updateProfile({ preferredTaskCategories: ['ERRAND'], rewardPreference: null })
  await api.forget('abc/de')
  assert.deepEqual(requests.map(r => [r.method, r.url]), [
    ['POST', '/api/agent/v1/threads/a%2Fb/runs/c%2Fd/cancel'],
    ['DELETE', '/api/agent/v1/threads/a%2Fb'],
    ['GET', '/api/agent/v1/memories'],
    ['PATCH', '/api/agent/v1/memories/profile'],
    ['DELETE', '/api/agent/v1/memories/abc%2Fde']
  ])
  assert.deepEqual(requests[3].data, { preferredTaskCategories: ['ERRAND'], rewardPreference: null })
})

test('仅启用业务服务时不把站点首页或错误响应当作空会话', async () => {
  for (const body of ['<!doctype html>', {}, { code: 'ERROR', data: {} }]) {
    await assert.rejects(client(body).api.threads(), /校园助手暂时不可用/)
  }
})
