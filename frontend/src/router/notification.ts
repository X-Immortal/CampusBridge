import type { RouteRecordRaw } from 'vue-router'

export default [
  { path: 'notifications', redirect: { name: 'message-notifications' } },
  { path: 'workspace/notifications', redirect: { name: 'message-notifications' } }
] satisfies RouteRecordRaw[]
