import axios from 'axios'
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as auth from '@/api/auth'
import { ApiError } from '@/api/http'
import type { JsonBody, Result, Schema } from '@/api/types'

type Role = NonNullable<Schema<'UserView'>['role']>
const sessionKey = 'campusbridge.session'
const lockName = 'campusbridge-auth'

function readIdentity(token: string | null) {
  if (!token) return null
  const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
  // Claims control UI visibility. API authorization remains server-side.
  const { sub, sid, role, verified } = JSON.parse(atob(payload)) as { sub: string; sid: string; role: Role; verified: boolean }
  return { id: Number(sub), sid, role, verified }
}

function storedVersion(fallback = '') {
  try { return localStorage.getItem(sessionKey) ?? '' } catch { return fallback }
}

let cookieQueue = Promise.resolve()

function withSessionCookie<T>(action: () => Promise<T>) {
  const next = cookieQueue.then(async () => globalThis.navigator?.locks
    ? navigator.locks.request(lockName, action)
    : action())
  cookieQueue = next.then(() => undefined, () => undefined)
  return next
}

export const useSessionStore = defineStore('session', () => {
  const accessToken = ref<string | null>(null)
  const ready = ref(false)
  const sessionVersion = ref(storedVersion())
  const identity = computed(() => readIdentity(accessToken.value))
  const isAdmin = computed(() => identity.value?.role === 'ADMIN')
  let refreshing: { version: string; promise: Promise<string> } | undefined

  function isCurrent(version: string) {
    return sessionVersion.value === version && storedVersion(version) === version
  }

  function requireCurrent(version: string) {
    if (!isCurrent(version)) throw new axios.CanceledError('登录会话已变化')
  }

  function remember(data: Result<'refresh'>) {
    if (!data.accessToken) throw new Error('服务器未签发访问令牌')
    accessToken.value = data.accessToken
    return data.accessToken
  }

  function announce(action: 'login' | 'logout' | 'expired') {
    const nonce = globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random()}`
    const version = `${action}:${nonce}`
    // Only a revision marker is stored. Credentials remain in memory and the HttpOnly cookie.
    try { localStorage.setItem(sessionKey, version) } catch { /* Storage may be disabled. */ }
    sessionVersion.value = version
    ready.value = true
  }

  function clear() {
    accessToken.value = null
    announce('logout')
  }

  function expire() {
    accessToken.value = null
    announce('expired')
  }

  function renewSession(expected = sessionVersion.value, sentToken = accessToken.value) {
    if (refreshing?.version === expected) return refreshing.promise
    const promise = withSessionCookie(async () => {
      requireCurrent(expected)
      if (accessToken.value && accessToken.value !== sentToken) return accessToken.value
      const previousSession = identity.value?.sid
      try {
        const data = await auth.refresh()
        requireCurrent(expected)
        if (previousSession && readIdentity(data.accessToken ?? null)?.sid !== previousSession) {
          expire()
          throw new axios.CanceledError('登录会话已变化')
        }
        return remember(data)
      } catch (error) {
        if (error instanceof ApiError && error.status === 401 && isCurrent(expected) && accessToken.value) expire()
        throw error
      }
    }).finally(() => {
      if (refreshing?.promise === promise) refreshing = undefined
    })
    refreshing = { version: expected, promise }
    return promise
  }

  async function restore() {
    if (ready.value) return
    const expected = sessionVersion.value
    try {
      await renewSession(expected)
    } catch {
      // An absent refresh cookie is normal for a first visit.
    } finally {
      if (isCurrent(expected)) ready.value = true
    }
  }

  function login(data: JsonBody<'login'>) {
    return withSessionCookie(async () => {
      const result = await auth.login(data)
      remember(result)
      announce('login')
    })
  }

  function logout() {
    return withSessionCookie(async () => {
      await auth.logout()
      clear()
    })
  }

  function listenForSessionChanges(onChange: () => void) {
    async function synchronize(event: StorageEvent) {
      if (event.key !== sessionKey) return
      const version = event.newValue ?? ''
      if (storedVersion() !== version || sessionVersion.value === version) return
      accessToken.value = null
      sessionVersion.value = version
      ready.value = !version.startsWith('login:')
      if (!ready.value) await restore()
      if (isCurrent(version)) onChange()
    }

    window.addEventListener('storage', synchronize)
    return () => window.removeEventListener('storage', synchronize)
  }

  return {
    accessToken, ready, identity, isAdmin, sessionVersion, isCurrent,
    renewSession, restore, login, logout, clear, expire, listenForSessionChanges
  }
})
