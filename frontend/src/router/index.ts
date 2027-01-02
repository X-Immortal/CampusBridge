import { createRouter, createWebHistory, type RouteLocationNormalized } from 'vue-router'
import type { useSessionStore } from '@/stores/session'
import UserLayout from '@/layouts/UserLayout.vue'
import AdminLayout from '@/layouts/AdminLayout.vue'
import { authRoutes } from './auth'
import discoveryRoutes from './discovery'
import accountRoutes from './account'
import taskRoutes from './task'
import communityRoutes from './community'
import agentRoutes from './agent'
import messageRoutes from './message'
import adminRoutes from './admin'

declare module 'vue-router' {
  interface RouteMeta {
    auth?: boolean
    admin?: boolean
    title?: string
    section?: 'discovery' | 'my-tasks' | 'messages' | 'agent' | 'account'
    inheritSection?: boolean
    resolveTab?: (to: RouteLocationNormalized) => string | Promise<string>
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
          ...discoveryRoutes, ...taskRoutes, ...communityRoutes, ...messageRoutes, ...accountRoutes, ...agentRoutes
        ]
      },
      { path: '/admin', component: AdminLayout, meta: { auth: true, admin: true }, children: adminRoutes },
      { path: '/:pathMatch(.*)*', name: 'not-found', meta: { title: '页面不存在' }, component: () => import('@/views/system/NotFound.vue') }
    ],
    scrollBehavior: (to, from, saved) => {
      if (saved) return saved
      if (to.name === 'discovery' && !to.hash) {
        const returning = from.name === 'discovery' && from.query.q && !to.query.q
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
    const tab = await to.meta.resolveTab?.(to)
    if (tab && tab !== to.query.tab) {
      return { path: to.path, query: { ...to.query, tab }, hash: to.hash }
    }
  })
  return router
}
