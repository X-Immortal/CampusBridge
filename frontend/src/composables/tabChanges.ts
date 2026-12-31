import { getCurrentScope, onScopeDispose, ref, watch } from 'vue'
import { clearFeedMemory } from './feedMemory'

export type TabChange =
  | { kind: 'profile' }
  | { kind: 'agent'; threadId: string }
  | { kind: 'check-in' }
  | { kind: 'reaction'; postId: number; type: 'LIKE' | 'MARK'; active: boolean; count: number }
  | { kind: 'block'; userId: number; blocked: boolean }
  | { kind: 'follow'; userId: number; following: boolean }
  | { kind: 'post'; postId: number; action: 'created' | 'edited' | 'deleted' | 'status' }
  | { kind: 'comments'; postId: number; action: 'created' | 'deleted' | 'pin' | 'like' }
  | { kind: 'task'; taskId: number; action: 'published' | 'updated' | 'reviewed' }

type Listener = (change: TabChange) => void
const listeners = new Set<Listener>()
const visible = ref(true)
let channel: BroadcastChannel | undefined

// 登录版本与会话同步共用，切换账号后丢弃旧标签页在途的通知。
export function connectTabChanges(userId: number, version: string) {
  if (typeof BroadcastChannel === 'undefined') return
  const source = new BroadcastChannel(`campusbridge:changes:${userId}:${version}`)
  channel = source
  const updateVisibility = () => { visible.value = !document.hidden }
  updateVisibility()
  document.addEventListener('visibilitychange', updateVisibility)
  source.onmessage = ({ data }: MessageEvent<TabChange>) => {
    if (channel !== source) return
    invalidateFeeds(data)
    for (const listener of listeners) listener(data)
  }
  return () => {
    document.removeEventListener('visibilitychange', updateVisibility)
    source.close()
    if (channel === source) channel = undefined
  }
}

function invalidateFeeds(change: TabChange) {
  switch (change.kind) {
    case 'profile':
    case 'follow': return clearFeedMemory()
    case 'reaction':
    case 'post': return clearFeedMemory('POST')
    case 'comments':
      if (change.action === 'created' || change.action === 'deleted') clearFeedMemory('POST')
      break
    case 'task':
      if (change.action !== 'reviewed') clearFeedMemory('TASK')
  }
}

export function announceChange(change: TabChange) {
  invalidateFeeds(change)
  channel?.postMessage(change)
  // 签到和黑名单也可能由当前页面的其他组件修改。
  if (change.kind === 'check-in' || change.kind === 'block') {
    for (const listener of listeners) listener(change)
  }
}

export function onTabChange(listener: Listener) {
  if (!getCurrentScope()) return
  listeners.add(listener)
  onScopeDispose(() => listeners.delete(listener))
}

// 同一个区域在后台收到多次变更，恢复可见且结束编辑后只读一次。
export function refreshOnChange(
  matches: (change: TabChange) => boolean,
  refresh: () => void,
  paused: () => boolean = () => false
) {
  const pending = ref(false)
  onTabChange(change => {
    if (matches(change)) pending.value = true
  })
  watch(() => pending.value && visible.value && !paused(), ready => {
    if (!ready) return
    pending.value = false
    refresh()
  })
}
