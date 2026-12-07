import type { RouteRecordRaw } from 'vue-router'

const workspace = () => import('@/views/chat/ChatWorkspaceView.vue')
export default [
  { path: 'conversations', alias: '/workspace/messages', name: 'conversations', component: workspace, meta: { auth: true } },
  {
    path: 'conversations/:conversationId(\\d+)', alias: '/workspace/messages/:conversationId(\\d+)',
    name: 'conversation-detail', component: workspace, meta: { auth: true }
  }
] satisfies RouteRecordRaw[]
