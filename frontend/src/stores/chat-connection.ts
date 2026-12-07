import { defineStore } from 'pinia'
import { ref, shallowRef } from 'vue'
import { createWsTicket } from '@/api/chat'
import { openChatSocket, parseChatFrame } from '@/api/chat-socket'
import type { ChatFrame, ChatSignal } from '@/api/chat-socket'
import { ApiError } from '@/api/http'
import { useInboxStore } from './inbox'
import { useSessionStore } from './session'

export const useChatConnection = defineStore('chat-connection', () => {
  const session = useSessionStore()
  const inbox = useInboxStore()
  const state = ref<'connecting' | 'connected' | 'disconnected'>('disconnected')
  const latest = shallowRef<ChatFrame>()
  const synchronization = ref(0)
  let socket: WebSocket | undefined
  let socketVersion: string | undefined
  let generation = 0
  let delay = 1000
  let reconnect: ReturnType<typeof setTimeout> | undefined
  let unreadTimer: ReturnType<typeof setTimeout> | undefined

  function refreshUnread() {
    clearTimeout(unreadTimer)
    unreadTimer = setTimeout(() => void inbox.refreshMessages().catch(() => {}), 150)
  }

  function stop() {
    generation++
    clearTimeout(reconnect)
    clearTimeout(unreadTimer)
    socket?.close()
    socket = undefined
    socketVersion = undefined
    latest.value = undefined
    state.value = 'disconnected'
  }

  async function open(current: number, version: string) {
    const active = () => current === generation && session.isCurrent(version) && Boolean(session.accessToken)
    if (!active()) return
    state.value = 'connecting'

    function scheduleReconnect() {
      if (!active()) return
      state.value = 'disconnected'
      reconnect = setTimeout(() => void open(current, version), delay)
      delay = Math.min(delay * 2, 30_000)
    }

    try {
      const { ticket } = await createWsTicket()
      if (!active()) return
      if (!ticket) throw new Error('服务端未签发私聊连接票据')
      const connection = openChatSocket(ticket)
      socket = connection
      socketVersion = version
      let openedAt = 0
      connection.onopen = () => {
        if (!active()) {
          connection.close()
          return
        }
        openedAt = Date.now()
        state.value = 'connected'
        synchronization.value++
        refreshUnread()
      }
      connection.onmessage = event => {
        if (!active()) return
        const frame = parseChatFrame(event.data)
        if (!frame) return
        latest.value = frame
        if (frame.type === 'MESSAGE') refreshUnread()
      }
      connection.onclose = async event => {
        if (socket === connection) socket = undefined
        if (!active()) return
        if (openedAt && Date.now() - openedAt >= 10_000) delay = 1000
        if (event.code === 1008) {
          try { await session.renewSession(version) } catch { /* Invalid renewal clears the session. */ }
        }
        scheduleReconnect()
      }
    } catch (error) {
      if (error instanceof ApiError && error.status && error.status >= 400 && error.status < 500 && error.status !== 429) {
        state.value = 'disconnected'
        return
      }
      scheduleReconnect()
    }
  }

  function connect() {
    stop()
    delay = 1000
    if (session.identity) void open(generation, session.sessionVersion)
  }

  function send(signal: ChatSignal) {
    if (socket?.readyState === WebSocket.OPEN && socketVersion !== undefined && session.isCurrent(socketVersion)) {
      socket.send(JSON.stringify(signal))
    }
  }

  return { state, latest, synchronization, connect, stop, send }
})
