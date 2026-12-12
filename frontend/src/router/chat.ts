import type { RouteRecordRaw } from 'vue-router'

const messages = () => import('@/views/chat/MessagesView.vue')

export default [
  { path: 'conversations', redirect: { name: 'messages' } },
  { path: 'workspace/messages', name: 'messages', component: messages, meta: { auth: true } },
  { path: 'workspace/messages/notifications', name: 'message-notifications', component: messages, meta: { auth: true } },
  {
    path: 'workspace/messages/:conversationId(\\d+)', name: 'message-thread',
    component: messages, meta: { auth: true }
  },
  {
    path: 'conversations/:conversationId(\\d+)', redirect: to => ({ name: 'message-thread', params: to.params })
  }
] satisfies RouteRecordRaw[]
