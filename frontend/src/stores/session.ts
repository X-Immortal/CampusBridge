import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as auth from '@/api/auth'
import type { Schema } from '@/api/types'

type Role = NonNullable<Schema<'UserView'>['role']>

function readIdentity(token: string | null) {
  if (!token) return null
  const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
  // These claims only control UI visibility. API authorization remains server-side.
  const { sub, sid, role, verified } = JSON.parse(atob(payload)) as { sub: string; sid: string; role: Role; verified: boolean }
  return { id: Number(sub), sid, role, verified }
}

let cookieQueue = Promise.resolve()

function withSessionCookie<T>(action: () => Promise<T>) {
  // Serialize cookie rotation across tabs when the browser provides Web Locks.
  const next = cookieQueue.then(async () => globalThis.navigator?.locks
    ? navigator.locks.request('campusbridge-auth', action)
    : action())
  cookieQueue = next.then(() => undefined, () => undefined)
  return next
}

export const useSessionStore = defineStore('session', () => {
  const accessToken = ref<string | null>(null)
  const ready = ref(false)
  const identity = computed(() => readIdentity(accessToken.value))
  const isAdmin = computed(() => identity.value?.role === 'ADMIN')
  let refreshing: Promise<string> | undefined

  function remember(data: Schema<'LoginView'>) {
    if (!data.accessToken) throw new Error('服务器未签发访问令牌')
    accessToken.value = data.accessToken
    return data.accessToken
  }

  function clear() {
    accessToken.value = null
    ready.value = true
  }

  function refresh() {
    refreshing ??= withSessionCookie(async () => remember(await auth.refresh()))
      .finally(() => { refreshing = undefined })
    return refreshing
  }

  async function restore() {
    if (ready.value) return
    try {
      await refresh()
    } catch {
      clear()
    } finally {
      ready.value = true
    }
  }

  function login(data: Schema<'LoginRequest'>) {
    return withSessionCookie(async () => {
      remember(await auth.login(data))
      ready.value = true
    })
  }

  function logout() {
    return withSessionCookie(async () => {
      await auth.logout()
      clear()
    })
  }

  return { accessToken, ready, identity, isAdmin, refresh, restore, login, logout, clear }
})
