import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { it } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { effectScope, nextTick, ref } from 'vue'
import { announceChange, connectTabChanges, onTabChange, refreshOnChange, type TabChange } from '@/composables/tabChanges'
import { feedRevision } from '@/composables/feedMemory'
import { useDiscoveryFollows } from '@/composables/useDiscoveryFollows'
import { useSessionStore } from '@/stores/session'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { http } from '@/api/http'

it('同一会话的关注立即生效，后台多次评论只在页面可见且结束编辑时刷新一次', { timeout: 3000 }, async context => {
  const page = Object.assign(new EventTarget(), { hidden: true })
  const original = Object.getOwnPropertyDescriptor(globalThis, 'document')
  Object.defineProperty(globalThis, 'document', { configurable: true, value: page })
  const scope = effectScope()
  const other = new BroadcastChannel(`campusbridge:changes:${uuid(2)}:login:test`)
  const disconnect = connectTabChanges(uuid(2), 'login:test')
  context.after(() => {
    scope.stop()
    disconnect?.()
    other.close()
    if (original) Object.defineProperty(globalThis, 'document', original)
    else Reflect.deleteProperty(globalThis, 'document')
  })

  const editing = ref(true)
  const updates: number[] = []
  const received: TabChange[] = []
  const follows = scope.run(() => {
    refreshOnChange(c => c.kind === 'comments' && c.postId === uuid(7),
      () => updates.push(7), () => editing.value)
    onTabChange(c => {
      received.push(c)
      if (c.kind === 'follow') announceChange({ kind: 'post', postId: uuid(7), action: 'status' })
    })
    return useDiscoveryFollows()
  })!
  const before = feedRevision()
  const acknowledgement = new Promise<void>(resolve => { other.onmessage = () => resolve() })
  other.postMessage({ kind: 'comments', postId: uuid(8), action: 'deleted' })
  other.postMessage({ kind: 'comments', postId: uuid(7), action: 'created' })
  other.postMessage({ kind: 'comments', postId: uuid(7), action: 'created' })
  other.postMessage({ kind: 'follow', userId: uuid(18), following: true })
  await acknowledgement
  assert.equal(follows.following(uuid(18)), true)
  assert.equal(received.length, 4)
  const checkIn = new Promise<TabChange>(resolve => { other.onmessage = event => resolve(event.data) })
  announceChange({ kind: 'check-in' })
  assert.deepEqual(received.at(-1), { kind: 'check-in' })
  assert.deepEqual(await checkIn, { kind: 'check-in' })
  assert.ok(feedRevision() > before)
  assert.deepEqual(updates, [])
  page.hidden = false
  page.dispatchEvent(new Event('visibilitychange'))
  await nextTick()
  assert.deepEqual(updates, [])
  editing.value = false
  await nextTick()
  page.dispatchEvent(new Event('visibilitychange'))
  await nextTick()
  assert.deepEqual(updates, [7])
})

it('任务编辑期间更新待办数，所有表单结束编辑后再刷新一次列表和详情', async context => {
  setActivePinia(createPinia())
  const session = useSessionStore()
  session.accessToken = `test.${btoa(JSON.stringify({ sub: uuid(2), role: 'USER' }))}.test`
  const original = http.defaults.adapter
  const scope = effectScope()
  context.after(() => { http.defaults.adapter = original; scope.stop() })
  http.defaults.adapter = async config => ({
    config, status: 200, statusText: 'OK', headers: {}, data: { code: 'SUCCESS', data: 3 }
  })
  const overview = useTaskOverviewStore()
  const editing = ref(true)
  scope.run(() => {
    overview.deferWhileEditing(() => editing.value)
    overview.deferWhileEditing(() => true)
  })
  await overview.refresh()
  await overview.refresh()
  assert.equal(overview.pending, 3)
  assert.equal(overview.revision, 0)
  editing.value = false
  await nextTick()
  assert.equal(overview.revision, 0)
  scope.stop()
  await nextTick()
  assert.equal(overview.revision, 1)
})
