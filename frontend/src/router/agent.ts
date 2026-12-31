import type { RouteRecordRaw } from 'vue-router'

export default [
  {
    path: 'workspace/agent/:threadId?', name: 'agent',
    component: () => import('@/views/agent/AgentView.vue'),
    meta: { title: '校园助手', auth: true, section: 'agent', layout: 'messages' }
  }
] satisfies RouteRecordRaw[]
