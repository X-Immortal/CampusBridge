import type { RouteRecordRaw } from 'vue-router'

export default [
  {
    path: 'notifications', alias: '/workspace/notifications', name: 'notifications',
    component: () => import('@/views/notification/NotificationCenterView.vue'), meta: { auth: true }
  }
] satisfies RouteRecordRaw[]
