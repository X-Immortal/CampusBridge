import type { RouteRecordRaw } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'

const authView = () => import('@/views/account/AuthView.vue')

export const authRoutes: RouteRecordRaw[] = [
  {
    path: '/auth',
    alias: '/login',
    component: AuthLayout,
    children: [{ path: '', name: 'login', component: authView, props: { mode: 'login' } }]
  },
  {
    path: '/register',
    component: AuthLayout,
    children: [{ path: '', name: 'register', component: authView, props: { mode: 'register' } }]
  },
  {
    path: '/reset-password',
    component: AuthLayout,
    children: [{ path: '', name: 'reset-password', component: authView, props: { mode: 'reset' } }]
  }
]

export default [
  { path: 'workspace/profile', alias: '/account', name: 'account', component: () => import('@/views/account/AccountView.vue'), meta: { auth: true } },
  { path: 'workspace/settings', redirect: { name: 'account', query: { section: 'security' } } },
  { path: 'workspace/points', name: 'points', component: () => import('@/views/account/PointsView.vue'), meta: { auth: true } },
  { path: 'users/:userId(\\d+)', name: 'user-profile', component: () => import('@/views/account/PublicProfileView.vue'), props: route => ({ userId: Number(route.params.userId) }) }
] satisfies RouteRecordRaw[]
