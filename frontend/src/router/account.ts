import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'

const authView = () => import('@/views/account/AuthView.vue')

export const authRoutes: RouteRecordRaw[] = [
  {
    path: '/auth',
    alias: '/login',
    component: AuthLayout,
    children: [{ path: '', name: 'login', meta: { title: '登录' }, component: authView, props: { mode: 'login' } }]
  },
  {
    path: '/register',
    component: AuthLayout,
    children: [{ path: '', name: 'register', meta: { title: '注册账号' }, component: authView, props: { mode: 'register' } }]
  },
  {
    path: '/reset-password',
    component: AuthLayout,
    children: [{ path: '', name: 'reset-password', meta: { title: '重置密码' }, component: authView, props: { mode: 'reset' } }]
  }
]

export default [
  {
    path: 'workspace/profile', alias: '/account', name: 'account',
    component: () => import('@/views/account/AccountView.vue'),
    meta: { title: '个人资料', auth: true, section: 'account' }
  },
  { path: 'workspace/settings', redirect: { name: 'account', query: { section: 'security' } } },
  {
    path: 'workspace/points', name: 'points',
    component: () => import('@/views/account/PointsView.vue'),
    meta: { title: '积分账户', auth: true, section: 'account' }
  },
  {
    path: `users/:userId(${uuidPattern})`, name: 'user-profile',
    component: () => import('@/views/account/PublicProfileView.vue'),
    props: route => ({ userId: String(route.params.userId ?? '') }),
    meta: { title: '个人主页', section: 'account', layout: 'profile' }
  }
] satisfies RouteRecordRaw[]
