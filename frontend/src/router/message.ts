import { useInboxStore } from '@/stores/inbox'
import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'

const messages = () => import('@/views/chat/MessagesView.vue')

export default [
  {
    path: 'messages', name: 'messages', component: messages,
    meta: {
      title: '私信', auth: true, section: 'messages', layout: 'messages',
      async resolveTab({ query: { tab } }) {
        if (tab === 'private' || tab === 'notifications') return tab
        const inbox = useInboxStore()
        await inbox.refreshCounts()
        return !inbox.messages && inbox.notifications ? 'notifications' : 'private'
      }
    }
  },
  {
    path: `messages/:conversationId(${uuidPattern})`, name: 'message-thread', component: messages,
    meta: { title: '私信', auth: true, section: 'messages', layout: 'thread' }
  }
] satisfies RouteRecordRaw[]
