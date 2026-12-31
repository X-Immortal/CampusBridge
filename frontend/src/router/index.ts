import { createRouter, createWebHistory } from 'vue-router'
import type { useSessionStore } from '@/stores/session'
import { useInboxStore } from '@/stores/inbox'
import UserLayout from '@/layouts/UserLayout.vue'
import AdminLayout from '@/layouts/AdminLayout.vue'
import accountRoutes, { authRoutes } from './account'
import taskRoutes from './task'
import communityRoutes from './community'
import notificationRoutes from './notification'
import chatRoutes from './chat'
import agentRoutes from './agent'
import adminRoutes from './admin'

declare module 'vue-router' {
  interface RouteMeta {
    auth?: boolean
    admin?: boolean
    title?: string
    section?: 'home' | 'my-tasks' | 'messages' | 'agent' | 'account'
    inheritSection?: boolean
    layout?: 'profile' | 'post' | 'post-editor' | 'desk' | 'dispute' | 'task-detail' | 'task-editor' | 'messages' | 'thread'
  }
}

export function safeRedirect(value: unknown, fallback = '/') {
  return typeof value === 'string' && /^\/(?![/\\])/.test(value) ? value : fallback
}

export function createCampusRouter(session: ReturnType<typeof useSessionStore>) {
  const router = createRouter({
    history: createWebHistory(),
    routes: [
      ...authRoutes,
      {
        path: '/',
        component: UserLayout,
        children: [
          {
            path: '', alias: '/discover', name: 'home',
            component: () => import('@/views/discovery/DiscoveryView.vue'),
            meta: { title: '发现', section: 'home' }
          },
          { path: 'home', redirect: '/workspace' },
          ...accountRoutes, ...taskRoutes, ...communityRoutes, ...notificationRoutes, ...chatRoutes, ...agentRoutes
        ]
      },
      { path: '/admin', component: AdminLayout, meta: { auth: true, admin: true }, children: adminRoutes },
      { path: '/:pathMatch(.*)*', name: 'not-found', meta: { title: '页面不存在' }, component: () => import('@/views/system/NotFound.vue') }
    ],
    scrollBehavior: (to, from, saved) => {
      if (saved) return saved
      if (to.name === 'home' && !to.hash) {
        const returning = from.name === 'home' && from.query.q && !to.query.q
        return { top: returning ? Number(router.options.history.state.discoveryTop) || 0 : 0 }
      }
      if (to.hash && document.getElementById(to.hash.slice(1))) {
        const header = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--header-offset')) || 60
        return { el: to.hash, top: header + 16 }
      }
      return to.path === from.path ? false : { top: 0 }
    }
  })

  router.beforeEach(async (to) => {
    await session.restore()
    if (to.meta.auth && !session.identity) {
      return router.hasRoute('login') ? { name: 'login', query: { redirect: to.fullPath } } : '/'
    }
    if (session.isAdmin && !to.meta.admin) return { name: 'admin-dashboard' }
    if (to.meta.admin && !session.isAdmin) return '/'
    if (to.name === 'messages' && to.query.tab !== 'private') {
      const inbox = useInboxStore()
      await inbox.refreshCounts()
      return !inbox.messages && inbox.notifications
        ? { name: 'message-notifications' }
        : { name: 'messages', query: { tab: 'private' } }
    }
  })
  return router
}
