import { createRouter, createWebHistory } from 'vue-router'
import type { useSessionStore } from '@/stores/session'
import UserLayout from '@/layouts/UserLayout.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AdminLayout from '@/layouts/AdminLayout.vue'
import accountRoutes, { authRoutes } from './account'
import taskRoutes from './task'
import communityRoutes from './community'
import notificationRoutes from './notification'
import chatRoutes from './chat'
import adminRoutes from './admin'

declare module 'vue-router' {
  interface RouteMeta {
    auth?: boolean
    admin?: boolean
    title?: string
  }
}

export function safeRedirect(value: unknown, fallback = '/') {
  return typeof value === 'string' && /^\/(?![/\\])/.test(value) ? value : fallback
}

export function createCampusRouter(session: ReturnType<typeof useSessionStore>) {
  const router = createRouter({
    history: createWebHistory(),
    routes: [
      {
        path: '/',
        component: AuthLayout,
        children: authRoutes
      },
      {
        path: '/',
        component: UserLayout,
        children: [
          { path: '', alias: '/discover', name: 'home', component: () => import('@/views/discovery/DiscoveryView.vue') },
          { path: 'home', redirect: '/workspace' },
          ...accountRoutes, ...taskRoutes, ...communityRoutes, ...notificationRoutes, ...chatRoutes
        ]
      },
      { path: '/admin', component: AdminLayout, meta: { auth: true, admin: true }, children: adminRoutes },
      { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/system/NotFound.vue') }
    ],
    scrollBehavior: () => ({ top: 0 })
  })

  router.beforeEach(async (to) => {
    await session.restore()
    if (to.meta.auth && !session.identity) {
      return router.hasRoute('login') ? { name: 'login', query: { redirect: to.fullPath } } : '/'
    }
    if (to.meta.admin && !session.isAdmin) return '/'
  })
  return router
}
