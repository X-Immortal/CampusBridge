import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'

const messages = () => import('@/views/chat/MessagesView.vue')

export default [
  { path: 'conversations', redirect: { name: 'messages', query: { tab: 'private' } } },
  {
    path: 'workspace/messages', name: 'messages',
    component: messages,
    meta: { title: '私信', auth: true, section: 'messages', layout: 'messages' }
  },
  {
    path: 'workspace/messages/notifications', name: 'message-notifications',
    component: messages, meta: { title: '通知', auth: true, section: 'messages', layout: 'messages' }
  },
  {
    path: 'workspace/messages/channel/:channel(task|social|system)', name: 'message-channel',
    redirect: to => ({ name: 'message-notifications', query: { ...to.query, kind: to.params.channel } })
  },
  {
    path: `workspace/messages/:conversationId(${uuidPattern})`, name: 'message-thread',
    component: messages, meta: { title: '私信', auth: true, section: 'messages', layout: 'thread' }
  },
  {
    path: `conversations/:conversationId(${uuidPattern})`, redirect: to => ({ name: 'message-thread', params: to.params })
  }
] satisfies RouteRecordRaw[]
